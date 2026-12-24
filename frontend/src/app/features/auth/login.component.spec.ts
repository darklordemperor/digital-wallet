import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AuthService } from '../../core/auth/auth.service';
import { LoginComponent } from './login.component';

describe('LoginComponent', () => {
  let auth: {
    login: ReturnType<typeof vi.fn>;
    loginMfa: ReturnType<typeof vi.fn>;
    isAdmin: ReturnType<typeof vi.fn>;
    signOutNotice: ReturnType<typeof vi.fn>;
  };

  beforeEach(async () => {
    auth = {
      login: vi.fn(() => of({ mfaRequired: true, challengeToken: 'challenge-1', expiresIn: 300 })),
      loginMfa: vi.fn(() => of({})),
      isAdmin: vi.fn(() => false),
      signOutNotice: vi.fn(() => null),
    };
    await TestBed.configureTestingModule({
      imports: [LoginComponent],
      providers: [provideRouter([]), { provide: AuthService, useValue: auth }],
    }).compileComponents();
  });

  function type(root: HTMLElement, selector: string, value: string): void {
    const input = root.querySelector<HTMLInputElement>(selector)!;
    input.value = value;
    input.dispatchEvent(new Event('input'));
  }

  function signIn(root: HTMLElement): void {
    type(root, '#login-email', 'alice@example.com');
    type(root, '#login-password', 'StrongPassword123!');
    root.querySelector('form')!.dispatchEvent(new Event('submit'));
  }

  it('asks for the authenticator code when 2FA is on, then signs in', () => {
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    const fixture = TestBed.createComponent(LoginComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;

    signIn(root);
    fixture.detectChanges();
    expect(navigate).not.toHaveBeenCalled();
    expect(root.querySelector('#login-code')).not.toBeNull();

    type(root, '#login-code', '123456');
    fixture.detectChanges();
    root.querySelector('form')!.dispatchEvent(new Event('submit'));

    expect(auth.loginMfa).toHaveBeenCalledWith('challenge-1', '123456');
    expect(navigate).toHaveBeenCalledWith(['/dashboard']);
  });

  it('says why the user was signed out', () => {
    auth.signOutNotice.mockReturnValue('idle');
    const fixture = TestBed.createComponent(LoginComponent);
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('no activity');
  });

  it('returns to the password step when the challenge expired', () => {
    auth.loginMfa.mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 401,
            error: { code: 'INVALID_MFA_CHALLENGE', detail: 'Sign in again.' },
          }),
      ),
    );
    const fixture = TestBed.createComponent(LoginComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;

    signIn(root);
    fixture.detectChanges();
    type(root, '#login-code', '123456');
    fixture.detectChanges();
    root.querySelector('form')!.dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    expect(root.querySelector('#login-code')).toBeNull();
    expect(root.textContent).toContain('Sign in again.');
  });
});

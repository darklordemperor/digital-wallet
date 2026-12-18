import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AuthService } from '../../core/auth/auth.service';
import { AccountApiService } from '../../core/services/account-api.service';
import { ChangePasswordComponent } from './change-password.component';

describe('ChangePasswordComponent', () => {
  let api: { changePassword: ReturnType<typeof vi.fn> };
  let auth: { logout: ReturnType<typeof vi.fn> };

  beforeEach(async () => {
    api = { changePassword: vi.fn(() => of(undefined)) };
    auth = { logout: vi.fn() };
    await TestBed.configureTestingModule({
      imports: [ChangePasswordComponent],
      providers: [
        provideRouter([]),
        { provide: AccountApiService, useValue: api },
        { provide: AuthService, useValue: auth },
      ],
    }).compileComponents();
  });

  function fill(root: HTMLElement, id: string, value: string): void {
    const input = root.querySelector<HTMLInputElement>(`#${id}`)!;
    input.value = value;
    input.dispatchEvent(new Event('input'));
  }

  function submit(root: HTMLElement): void {
    root.querySelector('form')!.dispatchEvent(new Event('submit'));
  }

  it('rejects mismatched confirmation without calling the API', () => {
    const fixture = TestBed.createComponent(ChangePasswordComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;

    fill(root, 'currentPassword', 'OldPassword1!');
    fill(root, 'newPassword', 'NewPassword1!');
    fill(root, 'confirmPassword', 'Different1!');
    submit(root);
    fixture.detectChanges();

    expect(api.changePassword).not.toHaveBeenCalled();
    expect(root.textContent).toContain('do not match');
  });

  it('signs out locally and goes to login after a successful change', () => {
    const router = TestBed.inject(Router);
    const navigate = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    const fixture = TestBed.createComponent(ChangePasswordComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;

    fill(root, 'currentPassword', 'OldPassword1!');
    fill(root, 'newPassword', 'NewPassword1!');
    fill(root, 'confirmPassword', 'NewPassword1!');
    submit(root);

    expect(api.changePassword).toHaveBeenCalledWith('OldPassword1!', 'NewPassword1!');
    expect(auth.logout).toHaveBeenCalledWith(false);
    expect(navigate).toHaveBeenCalledWith(['/auth/login'], {
      queryParams: { passwordChanged: 1 },
    });
  });

  it('shows the server message when the current password is wrong', () => {
    api.changePassword.mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 422,
            error: { code: 'CURRENT_PASSWORD_INCORRECT', detail: 'Current password is incorrect.' },
          }),
      ),
    );
    const fixture = TestBed.createComponent(ChangePasswordComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;

    fill(root, 'currentPassword', 'Wrong1234!');
    fill(root, 'newPassword', 'NewPassword1!');
    fill(root, 'confirmPassword', 'NewPassword1!');
    submit(root);
    fixture.detectChanges();

    expect(auth.logout).not.toHaveBeenCalled();
    expect(root.textContent).toContain('Current password is incorrect.');
  });
});

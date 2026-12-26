import { HttpErrorResponse } from '@angular/common/http';
import { Component, Type } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { of, throwError } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthService } from '../../core/auth/auth.service';
import { ForgotPasswordComponent } from './forgot-password.component';
import { ResetPasswordComponent } from './reset-password.component';
import { VerifyEmailComponent } from './verify-email.component';

@Component({ template: '' })
class LoginStubComponent {}

const linkInvalid = new HttpErrorResponse({ status: 422, error: { code: 'EMAIL_LINK_INVALID' } });

describe('pages for links in emails', () => {
  const auth = {
    forgotPassword: vi.fn(),
    resetPassword: vi.fn(),
    verifyEmail: vi.fn(),
    logout: vi.fn(),
  };
  let harness: RouterTestingHarness;

  beforeEach(async () => {
    Object.values(auth).forEach((method) => method.mockReset().mockReturnValue(of(undefined)));
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: 'auth/forgot', component: ForgotPasswordComponent },
          { path: 'auth/reset', component: ResetPasswordComponent },
          { path: 'auth/verify', component: VerifyEmailComponent },
          { path: 'auth/login', component: LoginStubComponent },
        ]),
        { provide: AuthService, useValue: auth },
      ],
    });
    harness = await RouterTestingHarness.create();
  });

  const open = async (url: string, page: Type<unknown>): Promise<HTMLElement> => {
    await harness.navigateByUrl(url, page);
    await harness.fixture.whenStable();
    return harness.routeNativeElement!;
  };
  const type = (root: HTMLElement, selector: string, value: string): void => {
    const input = root.querySelector<HTMLInputElement>(selector)!;
    input.value = value;
    input.dispatchEvent(new Event('input'));
    root.querySelector('form')!.dispatchEvent(new Event('submit'));
    harness.detectChanges();
  };

  it('asks for a link and does not say whether there is an account', async () => {
    const root = await open('/auth/forgot', ForgotPasswordComponent);
    type(root, '#forgot-email', 'nonsense');
    expect(auth.forgotPassword).not.toHaveBeenCalled();

    type(root, '#forgot-email', 'alice@example.com');
    expect(auth.forgotPassword).toHaveBeenCalledExactlyOnceWith('alice@example.com');
    expect(root.querySelector('[role="status"]')?.textContent).toContain('If this address has');
  });

  it('sets a new password and leaves no token in the address', async () => {
    const root = await open('/auth/reset#token=abc-1', ResetPasswordComponent);
    const router = TestBed.inject(Router);
    expect(router.url).toBe('/auth/reset');

    type(root, '#reset-password', 'short');
    expect(auth.resetPassword).not.toHaveBeenCalled();
    type(root, '#reset-password', 'AnotherPassword456!');
    expect(auth.resetPassword).toHaveBeenCalledExactlyOnceWith('abc-1', 'AnotherPassword456!');
    expect(auth.logout).toHaveBeenCalledExactlyOnceWith(false);
    await vi.waitFor(() => expect(router.url).toBe('/auth/login?passwordChanged=1'));
  });

  it('offers a new link when the old one is used up or missing', async () => {
    auth.resetPassword.mockReturnValue(throwError(() => linkInvalid));
    let root = await open('/auth/reset#token=abc-1', ResetPasswordComponent);
    type(root, '#reset-password', 'AnotherPassword456!');
    expect(root.querySelector('a[href="/auth/forgot"]')).not.toBeNull();
    expect(auth.logout).not.toHaveBeenCalled();

    await harness.navigateByUrl('/auth/login');
    root = await open('/auth/reset', ResetPasswordComponent);
    expect(root.querySelector('form')).toBeNull();
  });

  it('confirms the address only when asked to', async () => {
    const root = await open('/auth/verify#token=abc-2', VerifyEmailComponent);
    expect(auth.verifyEmail).not.toHaveBeenCalled();

    auth.verifyEmail.mockReturnValueOnce(throwError(() => new HttpErrorResponse({ status: 0 })));
    const confirm = (): void => {
      root.querySelector<HTMLButtonElement>('button.btn-wallet-primary')!.click();
      harness.detectChanges();
    };
    confirm();
    expect(root.querySelector('[role="alert"]')).not.toBeNull();
    confirm();
    expect(auth.verifyEmail).toHaveBeenLastCalledWith('abc-2');
    expect(root.querySelector('[role="status"]')?.textContent).toContain('is confirmed');
  });
});

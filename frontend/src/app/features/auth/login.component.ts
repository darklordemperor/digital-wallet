import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { isPasskeyCancelled, passkeysSupported } from '../../core/auth/passkeys';
import { ProblemDetail, isMfaChallenge } from '../../core/models/wallet.models';
import { describeHttpError } from '../../core/errors/http-error';
import { LanguageSwitcherComponent } from '../../core/i18n/language-switcher.component';

@Component({
  selector: 'app-login',
  imports: [LanguageSwitcherComponent, ReactiveFormsModule, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="min-h-dvh grid grid-cols-1 lg:grid-cols-2">
      <!-- Brand Hero -->
      <section
        class="bg-wallet-hero text-white p-8 sm:p-12 flex flex-col justify-between relative overflow-hidden"
      >
        <div class="flex items-center gap-3">
          <div
            class="h-10 w-10 rounded-xl bg-white/15 backdrop-blur flex items-center justify-center font-bold"
          >
            DW
          </div>
          <span class="font-semibold tracking-tight text-lg" i18n="@@login.digital-wallet"
            >Digital Wallet</span
          >
        </div>

        <div class="my-10 lg:my-0 max-w-md">
          <p
            class="text-sky-200 text-xs uppercase tracking-widest font-semibold mb-3"
            i18n="@@login.concurrency-safe-ledger"
          >
            Concurrency-Safe Ledger
          </p>
          <h1
            class="text-3xl sm:text-4xl font-bold leading-tight mb-4"
            i18n="@@login.instant-thb-transfers-backed-by-strict"
          >
            Instant THB transfers backed by strict ledger integrity.
          </h1>
          <p
            class="text-sky-100/90 text-sm sm:text-base leading-relaxed"
            i18n="@@login.every-top-up-and-transfer-runs"
          >
            Every top-up and transfer runs inside an idempotent, deadlock-free PostgreSQL
            transaction.
          </p>
        </div>

        <p class="text-xs text-sky-200/80" i18n="@@login.simulated-thb-portfolio-project-phase-1">
          Simulated THB portfolio project &bull; Phase 1
        </p>
      </section>

      <!-- Login Form -->
      <section class="flex items-center justify-center p-6 sm:p-10 bg-slate-50">
        <div
          class="w-full max-w-md bg-white rounded-2xl border border-slate-200 shadow-sm p-6 sm:p-8"
        >
          <div class="mb-4 flex justify-end"><app-language-switcher /></div>
          <h2 class="text-2xl font-bold text-slate-900 mb-1" i18n="@@login.title">Welcome back</h2>
          <p class="text-sm text-slate-600 mb-6" i18n="@@login.subtitle">
            Sign in to view your balance and transfer funds.
          </p>

          @if (passwordChanged) {
            <div
              role="status"
              class="mb-5 rounded-xl bg-emerald-50 border border-emerald-200 px-4 py-3 text-sm text-emerald-700"
              i18n="@@login.password-changed-sign-in-with-your"
            >
              Password changed. Sign in with your new password.
            </div>
          }

          @if (auth.signOutNotice(); as notice) {
            <div
              role="status"
              class="mb-5 rounded-xl bg-amber-50 border border-amber-200 px-4 py-3 text-sm text-amber-900"
            >
              @if (notice === 'idle') {
                <ng-container i18n="@@login.signed-out-idle"
                  >You were signed out because there was no activity for 15 minutes.</ng-container
                >
              } @else {
                <ng-container i18n="@@login.session-expired"
                  >Your session has ended. Please sign in again.</ng-container
                >
              }
            </div>
          }

          @if (errorMessage(); as error) {
            <div
              role="alert"
              class="mb-5 rounded-xl bg-red-50 border border-red-200 px-4 py-3 text-sm text-red-700"
            >
              {{ error }}
            </div>
          }

          @if (challengeToken()) {
            <form (submit)="$event.preventDefault(); submitCode()" class="space-y-4" novalidate>
              <div>
                <label
                  for="login-code"
                  class="block text-sm font-medium text-slate-700 mb-1.5"
                  i18n="@@login.authentication-code"
                >
                  Authentication code
                </label>
                <input
                  id="login-code"
                  type="text"
                  inputmode="numeric"
                  autocomplete="one-time-code"
                  maxlength="16"
                  [value]="code()"
                  (input)="code.set($any($event.target).value)"
                  class="font-money w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm text-slate-900 tracking-widest focus:outline-none focus:ring-2 focus:ring-blue-500"
                />
                <p class="mt-1 text-xs text-slate-500" i18n="@@login.enter-the-6-digit-code-from">
                  Enter the 6-digit code from your authenticator app, or a recovery code.
                </p>
              </div>
              <button
                type="submit"
                [disabled]="submitting() || !code().trim()"
                class="w-full btn-wallet-primary rounded-xl py-3 px-4 text-sm font-semibold min-h-12 cursor-pointer"
              >
                @if (submitting()) {
                  <ng-container i18n="@@login.verifying">Verifying...</ng-container>
                } @else {
                  <ng-container i18n="@@login.verify">Verify</ng-container>
                }
              </button>
              <button
                type="button"
                (click)="cancelMfa()"
                class="w-full text-sm text-slate-600 hover:underline cursor-pointer"
                i18n="@@login.back-to-sign-in"
              >
                Back to sign in
              </button>
            </form>
          } @else {
            <form [formGroup]="form" (ngSubmit)="onSubmit()" class="space-y-4" novalidate>
              <div>
                <label
                  for="login-email"
                  class="block text-sm font-medium text-slate-700 mb-1.5"
                  i18n="@@login.email"
                >
                  Email address
                </label>
                <input
                  id="login-email"
                  type="email"
                  formControlName="email"
                  autocomplete="email"
                  class="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-blue-500"
                />
                @if (form.controls.email.touched && form.controls.email.invalid) {
                  <p class="mt-1 text-xs text-red-600" i18n="@@login.enter-a-valid-email-address">
                    Enter a valid email address.
                  </p>
                }
              </div>

              <div>
                <label
                  for="login-password"
                  class="block text-sm font-medium text-slate-700 mb-1.5"
                  i18n="@@login.password"
                >
                  Password
                </label>
                <input
                  id="login-password"
                  type="password"
                  formControlName="password"
                  autocomplete="current-password"
                  class="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-blue-500"
                />
                @if (form.controls.password.touched && form.controls.password.invalid) {
                  <p class="mt-1 text-xs text-red-600" i18n="@@login.password-is-required">
                    Password is required.
                  </p>
                }
                <p class="mt-2 text-right text-sm">
                  <a
                    routerLink="/auth/forgot"
                    class="font-semibold text-blue-700 hover:underline"
                    i18n="@@login.forgotten-password"
                    >Forgotten password?</a
                  >
                </p>
              </div>

              <button
                type="submit"
                [disabled]="submitting()"
                class="w-full btn-wallet-primary rounded-xl py-3 px-4 text-sm font-semibold min-h-12 cursor-pointer"
              >
                @if (submitting()) {
                  <ng-container i18n="@@login.signingIn">Signing in...</ng-container>
                } @else {
                  <ng-container i18n="@@login.signIn">Sign in</ng-container>
                }
              </button>
            </form>
            @if (passkeysSupported) {
              <button
                type="button"
                (click)="signInWithPasskey()"
                [disabled]="submitting()"
                class="mt-3 w-full min-h-12 cursor-pointer rounded-xl border border-slate-300 px-4 py-3 text-sm font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-60"
                i18n="@@login.passkey"
              >
                Use a passkey
              </button>
            }
          }

          <p class="mt-6 text-center text-sm text-slate-600">
            <ng-container i18n="@@login.new-to-digital-wallet">New to Digital Wallet?</ng-container>
            <a
              routerLink="/auth/register"
              class="font-semibold text-blue-700 hover:underline"
              i18n="@@login.create-an-account"
            >
              Create an account
            </a>
          </p>
        </div>
      </section>
    </div>
  `,
})
export class LoginComponent {
  private readonly fb = inject(FormBuilder);
  protected readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  protected readonly passwordChanged =
    inject(ActivatedRoute).snapshot.queryParamMap.get('passwordChanged') !== null;

  protected readonly passkeysSupported = passkeysSupported();
  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly challengeToken = signal<string | null>(null);
  protected readonly code = signal('');

  protected readonly form = this.fb.nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required]],
  });

  protected submitCode(): void {
    const token = this.challengeToken();
    if (!token || !this.code().trim()) {
      return;
    }
    this.submitting.set(true);
    this.errorMessage.set(null);
    this.auth.loginMfa(token, this.code()).subscribe({
      next: () => {
        this.submitting.set(false);
        void this.router.navigate([this.auth.isAdmin() ? '/admin' : '/dashboard']);
      },
      error: (err: unknown) => {
        this.submitting.set(false);
        this.errorMessage.set(extractErrorMessage(err, 'The code is not valid.'));
        if (err instanceof HttpErrorResponse) {
          const code = (err.error as ProblemDetail | null)?.code;
          // The challenge is gone (expired, used up or account locked): start over with the password.
          if (code === 'INVALID_MFA_CHALLENGE' || code === 'ACCOUNT_LOCKED') {
            this.challengeToken.set(null);
          }
        }
      },
    });
  }

  protected signInWithPasskey(): void {
    this.submitting.set(true);
    this.errorMessage.set(null);
    this.auth.loginWithPasskey().subscribe({
      next: () => {
        this.submitting.set(false);
        void this.router.navigate([this.auth.isAdmin() ? '/admin' : '/dashboard']);
      },
      error: (err: unknown) => {
        this.submitting.set(false);
        if (!isPasskeyCancelled(err)) {
          this.errorMessage.set(
            extractErrorMessage(
              err,
              $localize`:@@login.passkey-failed:This passkey did not work. Use your password.`,
            ),
          );
        }
      },
    });
  }

  protected cancelMfa(): void {
    this.challengeToken.set(null);
    this.code.set('');
    this.errorMessage.set(null);
  }

  protected onSubmit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.submitting.set(true);
    this.errorMessage.set(null);

    const { email, password } = this.form.getRawValue();
    this.auth.login(email, password).subscribe({
      next: (res) => {
        this.submitting.set(false);
        if (isMfaChallenge(res)) {
          this.challengeToken.set(res.challengeToken);
          this.code.set('');
          return;
        }
        void this.router.navigate([this.auth.isAdmin() ? '/admin' : '/dashboard']);
      },
      error: (err: unknown) => {
        this.submitting.set(false);
        this.errorMessage.set(
          extractErrorMessage(err, 'Unable to sign in. Check your credentials.'),
        );
      },
    });
  }
}

function extractErrorMessage(err: unknown, fallback: string): string {
  return describeHttpError(err, fallback).message;
}

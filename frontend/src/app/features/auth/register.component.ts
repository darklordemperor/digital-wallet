import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { ProblemDetail } from '../../core/models/wallet.models';

@Component({
  selector: 'app-register',
  imports: [ReactiveFormsModule, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="min-h-dvh grid grid-cols-1 lg:grid-cols-2">
      <!-- Brand Hero -->
      <section class="bg-wallet-hero text-white p-8 sm:p-12 flex flex-col justify-between">
        <div class="flex items-center gap-3">
          <div
            class="h-10 w-10 rounded-xl bg-white/15 backdrop-blur flex items-center justify-center font-bold"
          >
            DW
          </div>
          <span class="font-semibold tracking-tight text-lg" i18n="@@register.digital-wallet"
            >Digital Wallet</span
          >
        </div>

        <div class="my-10 lg:my-0 max-w-md">
          <p
            class="text-sky-200 text-xs uppercase tracking-widest font-semibold mb-3"
            i18n="@@register.instant-onboarding"
          >
            Instant Onboarding
          </p>
          <h1
            class="text-3xl sm:text-4xl font-bold leading-tight mb-4"
            i18n="@@register.your-thb-wallet-is-provisioned-automatically"
          >
            Your THB wallet is provisioned automatically on sign-up.
          </h1>
          <p
            class="text-sky-100/90 text-sm sm:text-base leading-relaxed"
            i18n="@@register.top-up-simulated-thb-send-money"
          >
            Top up simulated THB, send money by email, and audit every credit and debit entry in
            real time.
          </p>
        </div>

        <p
          class="text-xs text-sky-200/80"
          i18n="@@register.simulated-thb-portfolio-project-phase-1"
        >
          Simulated THB portfolio project &bull; Phase 1
        </p>
      </section>

      <!-- Register Form -->
      <section class="flex items-center justify-center p-6 sm:p-10 bg-slate-50">
        <div
          class="w-full max-w-md bg-white rounded-2xl border border-slate-200 shadow-sm p-6 sm:p-8"
        >
          <h2 class="text-2xl font-bold text-slate-900 mb-1" i18n="@@register.create-your-account">
            Create your account
          </h2>
          <p class="text-sm text-slate-600 mb-6" i18n="@@register.start-with-a-fresh-thb-wallet">
            Start with a fresh THB wallet in seconds.
          </p>

          @if (errorMessage(); as error) {
            <div
              role="alert"
              class="mb-5 rounded-xl bg-red-50 border border-red-200 px-4 py-3 text-sm text-red-700"
            >
              {{ error }}
            </div>
          }

          <form [formGroup]="form" (ngSubmit)="onSubmit()" class="space-y-4" novalidate>
            <div>
              <label
                for="reg-name"
                class="block text-sm font-medium text-slate-700 mb-1.5"
                i18n="@@register.full-name"
              >
                Full name
              </label>
              <input
                id="reg-name"
                type="text"
                formControlName="fullName"
                autocomplete="name"
                class="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-blue-500"
              />
              @if (form.controls.fullName.touched && form.controls.fullName.invalid) {
                <p class="mt-1 text-xs text-red-600" i18n="@@register.full-name-is-required">
                  Full name is required.
                </p>
              }
            </div>

            <div>
              <label
                for="reg-email"
                class="block text-sm font-medium text-slate-700 mb-1.5"
                i18n="@@register.email-address"
              >
                Email address
              </label>
              <input
                id="reg-email"
                type="email"
                formControlName="email"
                autocomplete="email"
                class="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-blue-500"
              />
              @if (form.controls.email.touched && form.controls.email.invalid) {
                <p class="mt-1 text-xs text-red-600" i18n="@@register.enter-a-valid-email-address">
                  Enter a valid email address.
                </p>
              }
            </div>

            <div>
              <label
                for="reg-password"
                class="block text-sm font-medium text-slate-700 mb-1.5"
                i18n="@@register.password-min-8-characters"
              >
                Password (min. 8 characters)
              </label>
              <input
                id="reg-password"
                type="password"
                formControlName="password"
                autocomplete="new-password"
                class="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500 focus:border-blue-500"
              />
              @if (form.controls.password.touched && form.controls.password.invalid) {
                <p class="mt-1 text-xs text-red-600" i18n="@@register.password-must-be-at-least-8">
                  Password must be at least 8 characters.
                </p>
              }
            </div>

            <button
              type="submit"
              [disabled]="submitting()"
              class="w-full btn-wallet-primary rounded-xl py-3 px-4 text-sm font-semibold min-h-12 cursor-pointer"
            >
              @if (submitting()) {
                <ng-container i18n="@@register.creating-wallet">Creating wallet...</ng-container>
              } @else {
                <ng-container i18n="@@register.create-account">Create account</ng-container>
              }
            </button>
          </form>

          <p class="mt-6 text-center text-sm text-slate-600">
            <ng-container i18n="@@register.already-have-an-account"
              >Already have an account?</ng-container
            >
            <a
              routerLink="/auth/login"
              class="font-semibold text-blue-700 hover:underline"
              i18n="@@register.sign-in"
            >
              Sign in
            </a>
          </p>
        </div>
      </section>
    </div>
  `,
})
export class RegisterComponent {
  private readonly fb = inject(FormBuilder);
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);

  protected readonly form = this.fb.nonNullable.group({
    fullName: ['', [Validators.required, Validators.maxLength(120)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(255)]],
    password: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(128)]],
  });

  protected onSubmit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.submitting.set(true);
    this.errorMessage.set(null);

    const { email, password, fullName } = this.form.getRawValue();
    this.auth.register(email, password, fullName).subscribe({
      next: () => {
        this.submitting.set(false);
        void this.router.navigate(['/dashboard']);
      },
      error: (err: unknown) => {
        this.submitting.set(false);
        if (err instanceof HttpErrorResponse) {
          const body = err.error as ProblemDetail | null;
          this.errorMessage.set(body?.detail ?? 'Registration failed. Please try again.');
        } else {
          this.errorMessage.set('Registration failed. Please try again.');
        }
      },
    });
  }
}

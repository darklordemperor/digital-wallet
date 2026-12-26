import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { AuthService } from '../../core/auth/auth.service';
import { problemOf } from '../../core/errors/http-error';
import { AuthCardComponent } from './auth-card.component';
import { takeLinkToken } from './link-token';

@Component({
  selector: 'app-verify-email',
  imports: [AuthCardComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-auth-card>
      <h1 class="mb-4 text-2xl font-bold text-slate-900" i18n="@@verify-email.title">
        Email address
      </h1>
      @switch (state()) {
        @case ('done') {
          <p role="status" class="text-sm text-emerald-800" i18n="@@verify-email.done">
            Thank you, your email address is confirmed.
          </p>
        }
        @case ('invalid') {
          <p role="alert" class="text-sm text-red-700" i18n="@@auth-link.invalid">
            This link has expired or was used already.
          </p>
        }
        @default {
          @if (state() === 'failed') {
            <p role="alert" class="mb-4 text-sm text-red-700" i18n="@@verify-email.failed">
              That did not work. Please try again.
            </p>
          }
          <button
            type="button"
            (click)="confirm()"
            [disabled]="state() === 'busy'"
            class="btn-wallet-primary min-h-12 w-full cursor-pointer rounded-xl px-4 py-3 text-sm font-semibold"
            i18n="@@verify-email.confirm"
          >
            Confirm my email address
          </button>
        }
      }
    </app-auth-card>
  `,
})
export class VerifyEmailComponent {
  private readonly auth = inject(AuthService);
  private readonly token = takeLinkToken();

  protected readonly state = signal<'ready' | 'busy' | 'done' | 'invalid' | 'failed'>(
    this.token ? 'ready' : 'invalid',
  );

  /** Not by itself on opening: mail programs with a preview would confirm addresses nobody looked at. */
  protected confirm(): void {
    if (!this.token) {
      return;
    }
    this.state.set('busy');
    this.auth.verifyEmail(this.token).subscribe({
      next: () => this.state.set('done'),
      error: (err: unknown) =>
        this.state.set(problemOf(err)?.code === 'EMAIL_LINK_INVALID' ? 'invalid' : 'failed'),
    });
  }
}

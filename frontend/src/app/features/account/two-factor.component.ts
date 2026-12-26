import { problemOf } from '../../core/errors/http-error';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import QRCode from 'qrcode';
import { MfaSetupEntity, MfaStatusEntity } from '../../domain/entities/account/account.entity';
import { AccountFacade } from './data-access/account.facade';
import { SkeletonComponent } from '../../shared/ui/skeleton.component';

type Stage = 'idle' | 'setup' | 'codes' | 'disable';

/** TOTP two-factor authentication: set-up with a QR code, recovery codes, and turning it off. */
@Component({
  selector: 'app-two-factor',
  imports: [SkeletonComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="bg-white rounded-2xl border border-slate-200 shadow-sm p-5 sm:p-6 space-y-4">
      <div class="flex items-start justify-between gap-3">
        <div>
          <h2
            class="text-lg font-semibold text-slate-900"
            i18n="@@two-factor.two-factor-authentication"
          >
            Two-factor authentication
          </h2>
          <p class="text-sm text-slate-600" i18n="@@two-factor.sign-in-and-large-transfers-ask">
            Sign-in and large transfers ask for a code from an authenticator app.
          </p>
        </div>
        @if (status(); as s) {
          <span
            data-testid="mfa-status"
            [class]="
              s.enabled
                ? 'rounded-full border border-emerald-200 bg-emerald-50 px-2.5 py-0.5 text-xs font-semibold text-emerald-700'
                : 'rounded-full border border-slate-200 bg-slate-50 px-2.5 py-0.5 text-xs font-semibold text-slate-600'
            "
          >
            @if (s.enabled) {
              <ng-container i18n="@@two-factor.on">On</ng-container>
            } @else {
              <ng-container i18n="@@two-factor.off">Off</ng-container>
            }
          </span>
        }
      </div>

      @if (errorMessage(); as error) {
        <p role="alert" class="text-sm text-red-700">{{ error }}</p>
      }

      @switch (stage()) {
        @case ('setup') {
          @if (setup(); as s) {
            <ol class="list-decimal pl-5 space-y-3 text-sm text-slate-700">
              <li>
                <ng-container i18n="@@two-factor.scan-this-qr-code-with-google"
                  >Scan this QR code with Google Authenticator, Microsoft Authenticator or
                  similar.</ng-container
                >
                @if (qrDataUrl(); as qr) {
                  <img [src]="qr" alt="QR code for your authenticator app" class="mt-2 h-44 w-44" />
                }
                <p class="mt-1 text-xs text-slate-500">
                  <ng-container i18n="@@two-factor.can-t-scan-enter-this-key"
                    >Can't scan? Enter this key:</ng-container
                  >
                  <code class="font-mono break-all" data-testid="mfa-secret">{{ s.secret }}</code>
                </p>
              </li>
              <li>
                <ng-container i18n="@@two-factor.enter-the-6-digit-code-the"
                  >Enter the 6-digit code the app shows:</ng-container
                >
                <div class="mt-2 flex gap-2">
                  <label for="mfa-enable-code" class="sr-only" i18n="@@two-factor.code">Code</label>
                  <input
                    id="mfa-enable-code"
                    inputmode="numeric"
                    maxlength="6"
                    autocomplete="one-time-code"
                    [value]="code()"
                    (input)="code.set($any($event.target).value)"
                    class="font-money w-32 rounded-xl border border-slate-300 px-3 py-2 text-sm tracking-widest"
                  />
                  <button
                    type="button"
                    (click)="enable()"
                    [disabled]="busy()"
                    [class]="primary"
                    i18n="@@two-factor.turn-on"
                  >
                    Turn on
                  </button>
                  <button
                    type="button"
                    (click)="stage.set('idle')"
                    [class]="secondary"
                    i18n="@@two-factor.cancel"
                  >
                    Cancel
                  </button>
                </div>
              </li>
            </ol>
          }
        }
        @case ('codes') {
          <div class="rounded-xl border border-amber-200 bg-amber-50 p-4 space-y-2">
            <p
              class="text-sm font-semibold text-amber-900"
              i18n="@@two-factor.save-your-recovery-codes-now"
            >
              Save your recovery codes now
            </p>
            <p class="text-xs text-amber-800" i18n="@@two-factor.each-code-works-once-if-you">
              Each code works once if you lose your phone. They will not be shown again.
            </p>
            <ul
              class="grid grid-cols-2 gap-1 font-mono text-sm text-slate-900"
              data-testid="recovery-codes"
            >
              @for (c of recoveryCodes(); track c) {
                <li>{{ c }}</li>
              }
            </ul>
            <button
              type="button"
              (click)="finishCodes()"
              [class]="primary"
              i18n="@@two-factor.i-saved-them"
            >
              I saved them
            </button>
          </div>
        }
        @case ('disable') {
          <form (submit)="$event.preventDefault(); disable()" class="grid gap-3 sm:grid-cols-2">
            <div>
              <label
                for="mfa-disable-password"
                class="block text-xs font-medium text-slate-700"
                i18n="@@two-factor.password"
                >Password</label
              >
              <input
                id="mfa-disable-password"
                type="password"
                autocomplete="current-password"
                [value]="password()"
                (input)="password.set($any($event.target).value)"
                class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label
                for="mfa-disable-code"
                class="block text-xs font-medium text-slate-700"
                i18n="@@two-factor.code-or-recovery-code"
                >Code or recovery code</label
              >
              <input
                id="mfa-disable-code"
                maxlength="16"
                [value]="code()"
                (input)="code.set($any($event.target).value)"
                class="font-money w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div class="sm:col-span-2 flex gap-2">
              <button
                type="submit"
                [disabled]="busy()"
                [class]="danger"
                i18n="@@two-factor.turn-off"
              >
                Turn off
              </button>
              <button
                type="button"
                (click)="stage.set('idle')"
                [class]="secondary"
                i18n="@@two-factor.cancel"
              >
                Cancel
              </button>
            </div>
          </form>
        }
        @default {
          @if (loadingStatus()) {
            <app-skeleton variant="inline" />
          } @else if (status(); as s) {
            @if (s.enabled) {
              <p class="text-sm text-slate-600">
                {{ s.recoveryCodesRemaining }} recovery codes left.
              </p>
              <button
                type="button"
                (click)="startDisable()"
                [class]="secondary"
                i18n="@@two-factor.turn-off-two-factor"
              >
                Turn off two-factor
              </button>
            } @else {
              <button
                type="button"
                (click)="startSetup()"
                [disabled]="busy()"
                [class]="primary"
                i18n="@@two-factor.set-up-two-factor"
              >
                Set up two-factor
              </button>
            }
          }
        }
      }
    </section>
  `,
})
export class TwoFactorComponent implements OnInit {
  private readonly data = inject(AccountFacade);

  protected readonly primary =
    'px-4 py-2 rounded-xl text-sm font-semibold text-white bg-blue-600 hover:bg-blue-700 disabled:opacity-60 cursor-pointer';
  protected readonly secondary =
    'px-4 py-2 rounded-xl text-sm font-medium text-slate-700 border border-slate-300 bg-white hover:bg-slate-50 cursor-pointer';
  protected readonly danger =
    'px-4 py-2 rounded-xl text-sm font-semibold text-white bg-rose-600 hover:bg-rose-700 disabled:opacity-60 cursor-pointer';

  protected readonly status = signal<MfaStatusEntity | null>(null);
  protected readonly loadingStatus = signal(true);
  protected readonly stage = signal<Stage>('idle');
  protected readonly setup = signal<MfaSetupEntity | null>(null);
  protected readonly qrDataUrl = signal<string | null>(null);
  protected readonly code = signal('');
  protected readonly password = signal('');
  protected readonly recoveryCodes = signal<readonly string[]>([]);
  protected readonly busy = signal(false);
  protected readonly errorMessage = signal<string | null>(null);

  ngOnInit(): void {
    this.loadStatus();
  }

  protected startSetup(): void {
    this.busy.set(true);
    this.errorMessage.set(null);
    this.data.mfaSetup().subscribe({
      next: (setup) => {
        this.busy.set(false);
        this.setup.set(setup);
        this.code.set('');
        this.stage.set('setup');
        // Rendered locally: the secret never leaves the browser for a QR service.
        QRCode.toDataURL(setup.otpauthUri, { margin: 1, width: 176 })
          .then((url) => this.qrDataUrl.set(url))
          .catch(() => this.qrDataUrl.set(null));
      },
      error: (err: unknown) => this.fail(err, 'Could not start set-up.'),
    });
  }

  protected enable(): void {
    this.busy.set(true);
    this.errorMessage.set(null);
    this.data.mfaEnable(this.code()).subscribe({
      next: (res) => {
        this.busy.set(false);
        this.recoveryCodes.set(res.recoveryCodes);
        this.setup.set(null);
        this.qrDataUrl.set(null);
        this.stage.set('codes');
      },
      error: (err: unknown) => this.fail(err, 'The code is not valid.'),
    });
  }

  protected finishCodes(): void {
    this.recoveryCodes.set([]);
    this.stage.set('idle');
    this.loadStatus();
  }

  protected startDisable(): void {
    this.password.set('');
    this.code.set('');
    this.errorMessage.set(null);
    this.stage.set('disable');
  }

  protected disable(): void {
    this.busy.set(true);
    this.errorMessage.set(null);
    this.data.mfaDisable(this.password(), this.code()).subscribe({
      next: () => {
        this.busy.set(false);
        this.stage.set('idle');
        this.loadStatus();
      },
      error: (err: unknown) => this.fail(err, 'Could not turn two-factor off.'),
    });
  }

  private loadStatus(): void {
    this.loadingStatus.set(true);
    this.data.mfaStatus().subscribe({
      next: (s) => {
        this.status.set(s);
        this.loadingStatus.set(false);
      },
      error: () => this.loadingStatus.set(false),
    });
  }

  private fail(err: unknown, fallback: string): void {
    this.busy.set(false);
    const body = problemOf(err);
    this.errorMessage.set(body?.detail ?? fallback);
  }
}

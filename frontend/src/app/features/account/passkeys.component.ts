import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { isPasskeyCancelled, isPasskeyKnown, passkeysSupported } from '../../core/auth/passkeys';
import { problemOf } from '../../core/errors/http-error';
import { PasskeyEntity } from '../../domain/entities/account/account.entity';
import { AccountFacade } from './data-access/account.facade';
import { deviceName } from './device-name';

/** Account setting: sign in with fingerprint, face or PIN instead of the password. */
@Component({
  selector: 'app-passkeys',
  imports: [DatePipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section
      class="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm sm:p-6"
      aria-labelledby="passkeys-title"
    >
      <h2
        id="passkeys-title"
        class="text-lg font-semibold text-slate-900"
        i18n="@@passkeys.passkeys"
      >
        Passkeys
      </h2>
      <p class="mt-1 text-sm text-slate-600" i18n="@@passkeys.explanation">
        Sign in with your fingerprint, face or PIN instead of your password and code. A passkey only
        works on this site, so a fake site cannot ask for it.
      </p>
      @if (error(); as message) {
        <p role="alert" class="mt-3 text-sm text-red-700">{{ message }}</p>
      }
      <ul class="mt-4 divide-y divide-slate-100">
        @for (passkey of passkeys(); track passkey.id) {
          <li class="flex items-center justify-between gap-4 py-3">
            <div class="min-w-0">
              <p class="truncate text-sm font-semibold text-slate-900">{{ passkey.name }}</p>
              <p class="text-xs text-slate-600">
                @if (passkey.lastUsedAt; as used) {
                  <ng-container i18n="@@passkeys.last-used"
                    >Last used {{ used | date: 'medium' }}</ng-container
                  >
                } @else {
                  <ng-container i18n="@@passkeys.not-used-yet">Not used yet</ng-container>
                }
                &bull;
                @if (passkey.backedUp) {
                  <ng-container i18n="@@passkeys.synchronized"
                    >Synchronized between your devices</ng-container
                  >
                } @else {
                  <ng-container i18n="@@passkeys.only-on-one-device"
                    >Only on one device</ng-container
                  >
                }
              </p>
            </div>
            <button
              type="button"
              (click)="remove(passkey.id)"
              [disabled]="busy()"
              class="shrink-0 rounded-xl border border-slate-300 px-3 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-60 cursor-pointer"
              [attr.aria-label]="removeLabel(passkey.name)"
              i18n="@@passkeys.remove"
            >
              Remove
            </button>
          </li>
        }
      </ul>
      @if (supported) {
        <form
          class="mt-4 flex flex-col gap-3 sm:flex-row sm:items-end"
          (submit)="$event.preventDefault(); add()"
        >
          <div class="flex-1">
            <label
              for="passkey-password"
              class="mb-1 block text-sm font-medium text-slate-700"
              i18n="@@passkeys.current-password"
              >Your password</label
            >
            <input
              id="passkey-password"
              type="password"
              autocomplete="current-password"
              maxlength="128"
              [value]="password()"
              (input)="password.set($any($event.target).value)"
              class="w-full rounded-xl border border-slate-300 px-3 py-2.5 text-sm focus:outline-none focus:ring-2 focus:ring-blue-500"
            />
          </div>
          <button
            type="submit"
            [disabled]="busy() || !password()"
            class="rounded-xl bg-blue-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-blue-700 disabled:opacity-60 cursor-pointer"
            i18n="@@passkeys.add"
          >
            Add a passkey
          </button>
        </form>
      } @else {
        <p class="mt-3 text-sm text-slate-600" i18n="@@passkeys.not-supported">
          This browser does not support passkeys.
        </p>
      }
    </section>
  `,
})
export class PasskeysComponent {
  private readonly data = inject(AccountFacade);

  protected readonly supported = passkeysSupported();
  protected readonly passkeys = signal<readonly PasskeyEntity[]>([]);
  protected readonly password = signal('');
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  constructor() {
    this.load();
  }

  protected removeLabel(name: string): string {
    return $localize`:@@passkeys.remove-passkey:Remove ${name}:name:`;
  }

  protected add(): void {
    this.busy.set(true);
    this.error.set(null);
    const name = deviceName(navigator.userAgent) ?? 'Passkey';
    this.data.addPasskey(this.password(), name).subscribe({
      next: () => {
        this.password.set('');
        this.load();
      },
      error: (err: unknown) => this.fail(err),
    });
  }

  protected remove(id: string): void {
    this.busy.set(true);
    this.error.set(null);
    this.data.removePasskey(id).subscribe({
      next: () => this.load(),
      error: (err: unknown) => this.fail(err),
    });
  }

  private load(): void {
    this.data.passkeys().subscribe({
      next: (passkeys) => {
        this.passkeys.set(passkeys);
        this.busy.set(false);
      },
      error: (err: unknown) => this.fail(err),
    });
  }

  private fail(err: unknown): void {
    this.busy.set(false);
    if (isPasskeyCancelled(err)) {
      return;
    }
    this.error.set(
      isPasskeyKnown(err)
        ? $localize`:@@passkeys.known:This device already has a passkey for your account.`
        : (problemOf(err)?.detail ??
            $localize`:@@passkeys.failed:That did not work. Please try again.`),
    );
  }
}

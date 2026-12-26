import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { SessionEntity } from '../../domain/entities/account/account.entity';
import { AccountFacade } from './data-access/account.facade';
import { deviceName } from './device-name';

/** Account setting: where the user is signed in, and signing those devices out. */
@Component({
  selector: 'app-sessions',
  imports: [DatePipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section
      class="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm sm:p-6"
      aria-labelledby="sessions-title"
    >
      <h2
        id="sessions-title"
        class="text-lg font-semibold text-slate-900"
        i18n="@@sessions.signed-in-devices"
      >
        Signed-in devices
      </h2>
      <p class="mt-1 text-sm text-slate-600" i18n="@@sessions.sign-out-what-you-do-not-know">
        Sign out any device you do not know, then change your password.
      </p>
      @if (failed()) {
        <p role="alert" class="mt-3 text-sm text-red-700" i18n="@@sessions.failed">
          That did not work. Please try again.
        </p>
      }
      <ul class="mt-4 divide-y divide-slate-100">
        @for (device of devices(); track device.id) {
          <li class="flex items-center justify-between gap-4 py-3">
            <div class="min-w-0">
              <p class="truncate text-sm font-semibold text-slate-900">
                @if (device.name) {
                  {{ device.name }}
                } @else {
                  <ng-container i18n="@@sessions.unknown-device">Unknown device</ng-container>
                }
              </p>
              <p class="text-xs text-slate-600">
                @if (device.current) {
                  <span
                    class="font-semibold text-green-700"
                    data-testid="this-device"
                    i18n="@@sessions.this-device"
                    >This device</span
                  >
                } @else {
                  <ng-container i18n="@@sessions.last-active"
                    >Last active {{ device.lastActiveAt | date: 'medium' }}</ng-container
                  >
                }
              </p>
            </div>
            @if (!device.current) {
              <button
                type="button"
                (click)="end(device.id)"
                [disabled]="busy()"
                class="shrink-0 rounded-xl border border-slate-300 px-3 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-60 cursor-pointer"
                [attr.aria-label]="signOutLabel(device.name)"
                i18n="@@sessions.sign-out"
              >
                Sign out
              </button>
            }
          </li>
        }
      </ul>
      @if (others() > 1) {
        <button
          type="button"
          (click)="end(null)"
          [disabled]="busy()"
          class="mt-3 rounded-xl bg-red-700 px-4 py-2.5 text-sm font-semibold text-white hover:bg-red-800 disabled:opacity-60 cursor-pointer"
          i18n="@@sessions.sign-out-all-others"
        >
          Sign out all other devices
        </button>
      }
    </section>
  `,
})
export class SessionsComponent {
  private readonly data = inject(AccountFacade);

  private readonly sessions = signal<readonly SessionEntity[]>([]);
  protected readonly busy = signal(false);
  protected readonly failed = signal(false);

  protected readonly devices = computed(() =>
    this.sessions().map((session) => ({ ...session, name: deviceName(session.userAgent) })),
  );
  protected readonly others = computed(() => this.sessions().filter((s) => !s.current).length);

  constructor() {
    this.load();
  }

  protected signOutLabel(name: string | null): string {
    const device = name ?? $localize`:@@sessions.unknown-device:Unknown device`;
    return $localize`:@@sessions.sign-out-device:Sign out ${device}:device:`;
  }

  protected end(id: string | null): void {
    this.busy.set(true);
    this.failed.set(false);
    this.data.endSession(id).subscribe({
      next: () => this.load(),
      error: () => {
        this.failed.set(true);
        // It may have ended meanwhile, so show what is left.
        this.load();
      },
    });
  }

  private load(): void {
    this.data.sessions().subscribe({
      next: (sessions) => {
        this.sessions.set(sessions);
        this.busy.set(false);
      },
      error: () => {
        this.failed.set(true);
        this.busy.set(false);
      },
    });
  }
}

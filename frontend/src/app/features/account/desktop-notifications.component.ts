import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { DesktopNotificationService } from '../../core/notifications/desktop-notification.service';
import { BrowserCapabilityDirective } from '../../shared/directives/browser-capability.directive';

/** Account setting: desktop notifications for incoming transfers (asks the browser only on click). */
@Component({
  selector: 'app-desktop-notifications',
  imports: [BrowserCapabilityDirective],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section
      class="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm"
      aria-labelledby="desktop-notifications-title"
    >
      <h2
        id="desktop-notifications-title"
        class="text-lg font-semibold text-slate-900"
        i18n="@@desktop-notifications.desktop-notifications"
      >
        Desktop notifications
      </h2>
      <p
        class="mt-1 text-sm text-slate-600"
        i18n="@@desktop-notifications.get-a-notification-when-money-arrives"
      >
        Get a notification when money arrives while this tab is in the background. It never shows
        amounts or account numbers.
      </p>
      <div *appBrowserCapability="'notifications'; else unsupported" class="mt-4">
        @switch (desktop.permission()) {
          @case ('denied') {
            <p
              class="text-sm text-amber-700"
              role="status"
              i18n="@@desktop-notifications.notifications-are-blocked-for-this-site"
            >
              Notifications are blocked for this site. Allow them in your browser's site settings
              (the lock icon next to the address), then reload this page.
            </p>
          }
          @default {
            @if (desktop.active()) {
              <button
                type="button"
                (click)="desktop.disable()"
                class="rounded-xl border border-slate-300 bg-white px-4 py-2 text-sm font-semibold text-slate-700 hover:bg-slate-50 cursor-pointer"
                i18n="@@desktop-notifications.turn-off-desktop-notifications"
              >
                Turn off desktop notifications
              </button>
            } @else {
              <button
                type="button"
                (click)="enable()"
                class="rounded-xl bg-blue-700 px-4 py-2 text-sm font-semibold text-white hover:bg-blue-800 cursor-pointer"
                i18n="@@desktop-notifications.enable-desktop-notifications"
              >
                Enable desktop notifications
              </button>
            }
          }
        }
        @if (message(); as text) {
          <p class="mt-2 text-sm text-slate-600" role="status">{{ text }}</p>
        }
      </div>
      <ng-template #unsupported>
        <p
          class="mt-4 text-sm text-slate-500"
          i18n="@@desktop-notifications.this-browser-does-not-support-desktop"
        >
          This browser does not support desktop notifications here (they need https). The bell icon
          still shows every notification.
        </p>
      </ng-template>
    </section>
  `,
})
export class DesktopNotificationsComponent {
  protected readonly desktop = inject(DesktopNotificationService);
  protected readonly message = signal<string | null>(null);

  protected enable(): void {
    void this.desktop
      .enable()
      .then((on) =>
        this.message.set(on ? 'Desktop notifications are on.' : 'Notifications were not allowed.'),
      );
  }
}

import { Injectable, Signal, inject, signal } from '@angular/core';
import { BrowserCapabilityService } from './browser-capability.service';
import { BROWSER_WINDOW } from './browser-window';

/** App-level permission state. The browser's Notification.permission "default" is "prompt" here. */
export type AppPermissionState = 'granted' | 'denied' | 'prompt' | 'unsupported';
export type AppPermission = 'notifications';

/**
 * Permission state as signals. Reading the state never triggers a prompt; {@link requestNotifications}
 * must be called from a click handler (user activation) and is the only place that may show one.
 */
@Injectable({ providedIn: 'root' })
export class BrowserPermissionService {
  private readonly win = inject(BROWSER_WINDOW);
  private readonly capabilities = inject(BrowserCapabilityService);
  private readonly notifications = signal<AppPermissionState>(this.readNotificationPermission());

  constructor() {
    void this.watchNotificationChanges();
  }

  state(permission: AppPermission): Signal<AppPermissionState> {
    switch (permission) {
      case 'notifications':
        return this.notifications.asReadonly();
    }
  }

  /** Shows the browser prompt only while the state is "prompt"; otherwise returns the current state. */
  async requestNotifications(): Promise<AppPermissionState> {
    const current = this.notifications();
    if (current !== 'prompt') {
      return current;
    }
    const result = await this.notificationApi()!.requestPermission();
    const mapped = toAppState(result);
    this.notifications.set(mapped);
    return mapped;
  }

  private readNotificationPermission(): AppPermissionState {
    const api = this.notificationApi();
    return api ? toAppState(api.permission) : 'unsupported';
  }

  /** The Permissions API reports changes made in the browser settings while the page is open. */
  private async watchNotificationChanges(): Promise<void> {
    if (!this.notificationApi() || !this.capabilities.supports('permissionsApi')) {
      return;
    }
    try {
      const status = await this.win!.navigator.permissions.query({ name: 'notifications' });
      this.notifications.set(toAppState(status.state));
      status.onchange = () => this.notifications.set(toAppState(status.state));
    } catch {
      // Some browsers reject this permission name; Notification.permission is still read on demand.
    }
  }

  private notificationApi(): typeof Notification | null {
    if (!this.capabilities.supports('notifications')) {
      return null;
    }
    return (this.win as unknown as { Notification: typeof Notification }).Notification;
  }
}

function toAppState(value: NotificationPermission | PermissionState): AppPermissionState {
  return value === 'default' ? 'prompt' : value;
}

import { DOCUMENT } from '@angular/common';
import { Injectable, computed, effect, inject, signal } from '@angular/core';
import { AuthService } from '../auth/auth.service';
import { BrowserPermissionService } from '../permissions/browser-permission.service';
import { BROWSER_WINDOW } from '../permissions/browser-window';
import { NotificationStreamService } from './notification-stream.service';

const PREFERENCE_PREFIX = 'wallet.desktopNotifications.';
const MAX_SEEN = 200;

/**
 * Desktop notifications for live transfer events while the app is open in a background tab
 * (Kafka -> notifications table -> SSE -> NotificationStreamService -> here). Two separate switches:
 * the account preference (per user, in localStorage) and the browser's site permission. The permission is
 * requested only from {@link enable}, i.e. a click. Text is deliberately generic: a lock screen must not
 * show amounts, account numbers or codes.
 */
@Injectable({ providedIn: 'root' })
export class DesktopNotificationService {
  private readonly auth = inject(AuthService);
  private readonly stream = inject(NotificationStreamService);
  private readonly permissions = inject(BrowserPermissionService);
  private readonly win = inject(BROWSER_WINDOW);
  private readonly document = inject(DOCUMENT);

  readonly permission = this.permissions.state('notifications');
  private readonly preferenceVersion = signal(0);
  /** The user's choice for this account (independent of the browser permission). */
  readonly preferenceOn = computed(() => {
    this.preferenceVersion();
    const key = this.preferenceKey();
    return key !== null && this.storage()?.getItem(key) === 'on';
  });
  readonly active = computed(() => this.preferenceOn() && this.permission() === 'granted');

  private readonly seen = new Set<string>();
  private seenForUser: string | null = null;

  constructor() {
    effect(() => {
      const notice = this.stream.latestNotification();
      const userId = this.auth.user()?.id ?? null;
      if (userId !== this.seenForUser) {
        // Account switch or logout: events of the previous account must never show.
        this.seen.clear();
        this.seenForUser = userId;
      }
      if (!notice || !userId || !this.active()) {
        return;
      }
      this.show(notice.id);
    });
  }

  /** Call from a click handler only. Returns whether notifications are now on. */
  async enable(): Promise<boolean> {
    const state = await this.permissions.requestNotifications();
    if (state !== 'granted') {
      return false;
    }
    this.setPreference(true);
    return true;
  }

  disable(): void {
    this.setPreference(false);
  }

  private show(id: string): void {
    if (this.seen.has(id)) {
      return; // the same event again after an SSE reconnect
    }
    this.seen.add(id);
    if (this.seen.size > MAX_SEEN) {
      this.seen.delete(this.seen.values().next().value as string);
    }
    if (this.document.visibilityState === 'visible') {
      return; // the in-app toast and bell already show it
    }
    const NotificationCtor = (this.win as unknown as { Notification?: typeof Notification } | null)
      ?.Notification;
    if (!NotificationCtor) {
      return;
    }
    this.createNotification(NotificationCtor, id);
  }

  /** Constructing a Notification is what displays it. */
  private createNotification(ctor: typeof Notification, id: string): Notification {
    return new ctor('Digital Wallet', {
      body: 'You received a transfer. Open the app to see the details.',
      tag: `transfer-${id}`,
    });
  }

  private setPreference(on: boolean): void {
    const key = this.preferenceKey();
    if (!key) {
      return;
    }
    if (on) {
      this.storage()?.setItem(key, 'on');
    } else {
      this.storage()?.removeItem(key);
    }
    this.preferenceVersion.update((v) => v + 1);
  }

  private preferenceKey(): string | null {
    const id = this.auth.user()?.id;
    return id ? PREFERENCE_PREFIX + id : null;
  }

  private storage(): Storage | null {
    try {
      return this.win?.localStorage ?? null;
    } catch {
      return null;
    }
  }
}

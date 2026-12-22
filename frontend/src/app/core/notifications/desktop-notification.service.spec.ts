import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { AuthService } from '../auth/auth.service';
import { LiveNotification, UserSummary } from '../models/wallet.models';
import {
  AppPermissionState,
  BrowserPermissionService,
} from '../permissions/browser-permission.service';
import { BROWSER_WINDOW } from '../permissions/browser-window';
import { DesktopNotificationService } from './desktop-notification.service';
import { NotificationStreamService } from './notification-stream.service';

describe('DesktopNotificationService', () => {
  const user = signal<Partial<UserSummary> | null>({ id: 'u-1' });
  const latest = signal<LiveNotification | null>(null);
  const permission = signal<AppPermissionState>('prompt');
  let shown: { title: string; options: NotificationOptions }[];
  let requestNotifications: ReturnType<typeof vi.fn>;

  function event(id: string): LiveNotification {
    return {
      id,
      type: 'TRANSFER_RECEIVED',
      title: 't',
      body: 'b',
      amount: 99,
      currency: 'THB',
      createdAt: '',
    };
  }

  function setup(): DesktopNotificationService {
    shown = [];
    localStorage.clear();
    user.set({ id: 'u-1' });
    latest.set(null);
    permission.set('prompt');
    requestNotifications = vi.fn(async () => {
      permission.set('granted');
      return 'granted';
    });
    class FakeNotification {
      constructor(title: string, options: NotificationOptions) {
        shown.push({ title, options });
      }
    }
    TestBed.configureTestingModule({
      providers: [
        { provide: AuthService, useValue: { user } },
        { provide: NotificationStreamService, useValue: { latestNotification: latest } },
        {
          provide: BrowserPermissionService,
          useValue: { state: () => permission, requestNotifications },
        },
        { provide: BROWSER_WINDOW, useValue: { Notification: FakeNotification, localStorage } },
      ],
    });
    vi.spyOn(document, 'visibilityState', 'get').mockReturnValue('hidden');
    return TestBed.inject(DesktopNotificationService);
  }

  afterEach(() => vi.restoreAllMocks());

  function push(notice: LiveNotification) {
    latest.set(notice);
    TestBed.tick();
  }

  it('shows nothing until the user enables it, then a generic message once per event', async () => {
    const service = setup();
    push(event('n-1'));
    expect(shown).toHaveLength(0);
    expect(requestNotifications).not.toHaveBeenCalled();

    expect(await service.enable()).toBe(true);
    push(event('n-2'));
    push({ ...event('n-2') }); // replay after an SSE reconnect
    expect(shown).toHaveLength(1);
    expect(shown[0].options.body).not.toContain('99');
    expect(shown[0].options.tag).toBe('transfer-n-2');
  });

  it('keeps the preference per account and stops after logout or when turned off', async () => {
    const service = setup();
    await service.enable();

    user.set({ id: 'u-2' });
    push(event('n-3'));
    expect(shown).toHaveLength(0);
    expect(service.preferenceOn()).toBe(false);

    user.set({ id: 'u-1' });
    expect(service.preferenceOn()).toBe(true);
    service.disable();
    push(event('n-4'));
    expect(shown).toHaveLength(0);
  });

  it('does not turn on when the permission is denied', async () => {
    const service = setup();
    requestNotifications.mockResolvedValue('denied');
    expect(await service.enable()).toBe(false);
    expect(service.preferenceOn()).toBe(false);
  });
});

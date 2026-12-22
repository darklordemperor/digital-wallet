import { TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { BrowserCapabilityService } from './browser-capability.service';
import { BrowserPermissionService } from './browser-permission.service';
import { BROWSER_WINDOW } from './browser-window';

interface FakeOptions {
  secure?: boolean;
  notification?: NotificationPermission | null;
  permissionsApi?: boolean;
  share?: boolean;
  picker?: boolean;
}

function fakeWindow(opts: FakeOptions = {}) {
  const requestPermission = vi.fn(async () => 'granted' as NotificationPermission);
  const status = { state: 'prompt' as PermissionState, onchange: null as null | (() => void) };
  const NotificationFake = Object.assign(
    function Notification() {
      return undefined;
    },
    {
      permission: opts.notification ?? 'default',
      requestPermission,
    },
  );
  const win = {
    isSecureContext: opts.secure ?? true,
    URL: { createObjectURL: () => 'blob:x' },
    navigator: {
      ...(opts.share ? { share: vi.fn(), canShare: vi.fn(() => true) } : {}),
      ...(opts.permissionsApi ? { permissions: { query: vi.fn(async () => status) } } : {}),
    },
    ...(opts.notification === null ? {} : { Notification: NotificationFake }),
    ...(opts.picker ? { showSaveFilePicker: vi.fn() } : {}),
  };
  return { win, requestPermission, status };
}

function setup(opts: FakeOptions = {}) {
  const fake = fakeWindow(opts);
  TestBed.configureTestingModule({ providers: [{ provide: BROWSER_WINDOW, useValue: fake.win }] });
  return {
    ...fake,
    capabilities: TestBed.inject(BrowserCapabilityService),
    permissions: TestBed.inject(BrowserPermissionService),
  };
}

describe('BrowserCapabilityService', () => {
  it('detects each API separately', () => {
    const { capabilities } = setup({ share: true });
    expect(capabilities.supports('download')).toBe(true);
    expect(capabilities.supports('share')).toBe(true);
    expect(capabilities.supports('shareFiles')).toBe(true);
    expect(capabilities.supports('saveFilePicker')).toBe(false);
    expect(capabilities.supports('permissionsApi')).toBe(false);
  });

  it('treats secure-context-only APIs as missing on plain http', () => {
    const { capabilities } = setup({ secure: false, share: true, picker: true });
    expect(capabilities.supports('share')).toBe(false);
    expect(capabilities.supports('saveFilePicker')).toBe(false);
    expect(capabilities.supports('notifications')).toBe(false);
    expect(capabilities.supports('download')).toBe(true);
  });
});

describe('BrowserPermissionService', () => {
  it('maps the browser "default" to prompt and never asks on its own', () => {
    const { permissions, requestPermission } = setup();
    expect(permissions.state('notifications')()).toBe('prompt');
    expect(requestPermission).not.toHaveBeenCalled();
  });

  it('is unsupported without the Notification API', async () => {
    const { permissions } = setup({ notification: null });
    expect(permissions.state('notifications')()).toBe('unsupported');
    expect(await permissions.requestNotifications()).toBe('unsupported');
  });

  it('asks once from prompt and does not ask again when denied', async () => {
    const granted = setup();
    expect(await granted.permissions.requestNotifications()).toBe('granted');
    expect(granted.permissions.state('notifications')()).toBe('granted');

    TestBed.resetTestingModule();
    const denied = setup({ notification: 'denied' });
    expect(await denied.permissions.requestNotifications()).toBe('denied');
    expect(denied.requestPermission).not.toHaveBeenCalled();
  });

  it('follows changes reported by the Permissions API', async () => {
    const { permissions, status } = setup({ permissionsApi: true });
    await Promise.resolve();
    await Promise.resolve();
    status.state = 'denied';
    status.onchange?.();
    expect(permissions.state('notifications')()).toBe('denied');
  });

  it('keeps the startup state when the browser rejects the permission query', async () => {
    const fake = fakeWindow({ notification: 'granted', permissionsApi: true });
    const query = vi.fn().mockRejectedValue(new TypeError('unsupported permission name'));
    Object.assign(fake.win.navigator, { permissions: { query } });
    TestBed.configureTestingModule({
      providers: [{ provide: BROWSER_WINDOW, useValue: fake.win }],
    });
    const permissions = TestBed.inject(BrowserPermissionService);
    await vi.waitFor(() => expect(query).toHaveBeenCalledOnce());
    await Promise.resolve();
    expect(permissions.state('notifications')()).toBe('granted');
  });
});

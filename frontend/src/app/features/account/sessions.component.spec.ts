import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AccountApiService } from '../../core/api/account-api.service';
import { SignedInDevice } from '../../core/models/wallet.models';
import { SessionsComponent } from './sessions.component';

describe('SessionsComponent', () => {
  const device = (id: string, current: boolean): SignedInDevice => ({
    id,
    userAgent: current ? 'Mozilla/5.0 (Windows NT 10.0) Firefox/140.0' : null,
    startedAt: '2026-12-26T01:00:00Z',
    lastActiveAt: '2026-12-26T02:00:00Z',
    current,
  });
  let devices: SignedInDevice[];
  let api: Record<'sessions' | 'endSession' | 'endOtherSessions', ReturnType<typeof vi.fn>>;
  let fixture: ComponentFixture<SessionsComponent>;
  let root: HTMLElement;

  beforeEach(() => {
    devices = [device('here', true), device('phone', false), device('tablet', false)];
    api = {
      sessions: vi.fn(() => of(devices)),
      endSession: vi.fn((id: string) => {
        devices = devices.filter((d) => d.id !== id);
        return of(undefined);
      }),
      endOtherSessions: vi.fn(() => {
        devices = devices.filter((d) => d.current);
        return of(undefined);
      }),
    };
    TestBed.configureTestingModule({
      imports: [SessionsComponent],
      providers: [{ provide: AccountApiService, useValue: api }],
    });
    fixture = TestBed.createComponent(SessionsComponent);
    fixture.detectChanges();
    root = fixture.nativeElement as HTMLElement;
  });

  const click = (label: string): void => {
    const buttons = [...root.querySelectorAll('button')];
    buttons.find((b) => b.textContent.trim() === label)!.click();
    fixture.detectChanges();
  };

  it('marks this device and offers sign-out only for the others', () => {
    const items = [...root.querySelectorAll('li')];
    expect(items[0].textContent).toContain('Firefox, Windows');
    expect(items[0].textContent).toContain('This device');
    expect(items[0].querySelector('button')).toBeNull();
    expect(items[1].textContent).toContain('Unknown device');
    expect(items[1].querySelector('button')?.getAttribute('aria-label')).toBe(
      'Sign out Unknown device',
    );
  });

  it('signs out one device, then all others', () => {
    click('Sign out');
    expect(api.endSession).toHaveBeenCalledExactlyOnceWith('phone');
    expect(root.querySelectorAll('li')).toHaveLength(2);

    click('Sign out');
    devices = [device('here', true), device('a', false), device('b', false)];
    fixture = TestBed.createComponent(SessionsComponent);
    fixture.detectChanges();
    root = fixture.nativeElement as HTMLElement;
    click('Sign out all other devices');
    expect(root.querySelectorAll('li')).toHaveLength(1);
    expect(root.textContent).not.toContain('Sign out all other devices');
  });

  it('says so when it fails and shows what is left', () => {
    api['endSession'].mockReturnValue(throwError(() => new Error('gone')));
    click('Sign out');
    expect(root.querySelector('[role="alert"]')).not.toBeNull();
    expect(api.sessions).toHaveBeenCalledTimes(2);
  });
});

import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthService } from '../auth/auth.service';
import { IDLE_LIMIT_MS, IDLE_WARNING_MS, IdleSessionService } from './idle-session.service';

const KEY = 'digital_wallet_last_activity';

describe('IdleSessionService', () => {
  const signedIn = signal(true);
  const logout = vi.fn(() => signedIn.set(false));
  const renewIfOlderThan = vi.fn();
  let service: IdleSessionService;

  beforeEach(() => {
    vi.useFakeTimers();
    localStorage.clear();
    signedIn.set(true);
    logout.mockClear();
    renewIfOlderThan.mockClear();
    TestBed.configureTestingModule({
      providers: [
        { provide: AuthService, useValue: { isAuthenticated: signedIn, logout, renewIfOlderThan } },
      ],
    });
    service = TestBed.inject(IdleSessionService);
  });

  afterEach(() => {
    TestBed.resetTestingModule();
    vi.useRealTimers();
    localStorage.clear();
  });

  const move = (): boolean => window.dispatchEvent(new Event('pointermove'));

  it('warns in the last minute, then signs out', () => {
    service.start();
    vi.advanceTimersByTime(IDLE_LIMIT_MS - IDLE_WARNING_MS - 1000);
    expect(service.warning()).toBe(false);

    vi.advanceTimersByTime(1000);
    expect(service.warning()).toBe(true);
    expect(service.secondsLeft()).toBe(60);

    vi.advanceTimersByTime(IDLE_WARNING_MS);
    expect(logout).toHaveBeenCalledExactlyOnceWith(true, 'idle');
    expect(service.warning()).toBe(false);
  });

  it('renews the token for somebody who is active, not for an empty chair', () => {
    service.start();
    vi.advanceTimersByTime(IDLE_LIMIT_MS - 1000);
    expect(renewIfOlderThan).not.toHaveBeenCalled();
    service.stay();
    vi.advanceTimersByTime(2000);
    move();
    expect(renewIfOlderThan).toHaveBeenCalledExactlyOnceWith(10 * 60_000);
  });

  it('never bothers somebody who is active', () => {
    service.start();
    for (let minute = 0; minute < 60; minute++) {
      vi.advanceTimersByTime(60_000);
      move();
    }
    expect(service.warning()).toBe(false);
    expect(logout).not.toHaveBeenCalled();
  });

  it('is answered by the button only, not by a movement', () => {
    service.start();
    vi.advanceTimersByTime(IDLE_LIMIT_MS - 30_000);
    move();
    expect(service.warning()).toBe(true);

    service.stay();
    expect(service.warning()).toBe(false);
    vi.advanceTimersByTime(IDLE_LIMIT_MS - IDLE_WARNING_MS - 1000);
    expect(logout).not.toHaveBeenCalled();
  });

  it('counts activity in another tab', () => {
    service.start();
    vi.advanceTimersByTime(IDLE_LIMIT_MS - 30_000);
    localStorage.setItem(KEY, String(Date.now()));
    vi.advanceTimersByTime(60_000);
    expect(service.warning()).toBe(false);
    expect(logout).not.toHaveBeenCalled();
  });

  it('ends a session that was left closed for too long', () => {
    localStorage.setItem(KEY, String(Date.now() - IDLE_LIMIT_MS));
    service.start();
    expect(logout).toHaveBeenCalledExactlyOnceWith(true, 'idle');
  });

  it('does not let the first movement after sleep revive the session', () => {
    service.start();
    vi.setSystemTime(Date.now() + IDLE_LIMIT_MS);
    move();
    expect(logout).toHaveBeenCalledOnce();
  });

  it('starts counting again when the user signs in on a page that was open for long', () => {
    signedIn.set(false);
    service.start();
    vi.advanceTimersByTime(2 * IDLE_LIMIT_MS);
    expect(logout).not.toHaveBeenCalled();
    move();
    signedIn.set(true);
    vi.advanceTimersByTime(5000);
    expect(logout).not.toHaveBeenCalled();
  });
});

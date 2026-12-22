import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import {
  ActivatedRouteSnapshot,
  Router,
  RouterStateSnapshot,
  UrlTree,
  provideRouter,
} from '@angular/router';
import { AuthService } from '../auth/auth.service';
import { adminGuard, authGuard, guestGuard } from './auth.guard';

describe('auth guards', () => {
  const authenticated = signal(false);
  const admin = signal(false);

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: AuthService, useValue: { isAuthenticated: authenticated, isAdmin: admin } },
      ],
    });
  });

  const run = (guard: typeof authGuard) =>
    TestBed.runInInjectionContext(() =>
      guard({} as ActivatedRouteSnapshot, {} as RouterStateSnapshot),
    );

  const urlOf = (result: unknown) => TestBed.inject(Router).serializeUrl(result as UrlTree);

  it('authGuard allows signed-in users', () => {
    authenticated.set(true);
    expect(run(authGuard)).toBe(true);
  });

  it('authGuard redirects guests to login', () => {
    authenticated.set(false);
    expect(urlOf(run(authGuard))).toBe('/auth/login');
  });

  it('guestGuard redirects signed-in users to the dashboard', () => {
    authenticated.set(true);
    expect(urlOf(run(guestGuard))).toBe('/dashboard');
  });

  it('adminGuard allows admins and sends everyone else to the dashboard', () => {
    admin.set(true);
    expect(run(adminGuard)).toBe(true);
    admin.set(false);
    expect(urlOf(run(adminGuard))).toBe('/dashboard');
  });

  it('guestGuard allows guests', () => {
    authenticated.set(false);
    expect(run(guestGuard)).toBe(true);
  });
});

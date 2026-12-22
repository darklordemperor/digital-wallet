import { LOCALE_ID } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { BROWSER_WINDOW } from '../permissions/browser-window';
import { LocaleService } from './locale.service';

function setup(locale: string, pathname: string) {
  const location = { pathname, assign: vi.fn(), replace: vi.fn() };
  localStorage.clear();
  sessionStorage.clear();
  TestBed.configureTestingModule({
    providers: [
      { provide: LOCALE_ID, useValue: locale },
      { provide: BROWSER_WINDOW, useValue: { location, localStorage, sessionStorage } },
    ],
  });
  return { service: TestBed.inject(LocaleService), location };
}

describe('LocaleService', () => {
  it('maps the same route between the English and Thai builds without query or hash', () => {
    const en = setup('en-US', '/transfer/receipt/abc');
    expect(en.service.urlFor('th')).toBe('/th/transfer/receipt/abc');
    TestBed.resetTestingModule();
    const th = setup('th', '/th/history');
    expect(th.service.current).toBe('th');
    expect(th.service.urlFor('en')).toBe('/history');
    expect(th.service.urlFor('th')).toBe('/th/history');
  });

  it('remembers the choice and loads the other build', () => {
    const { service, location } = setup('en-US', '/dashboard');
    service.switchTo('th');
    expect(localStorage.getItem('wallet.language')).toBe('th');
    expect(location.assign).toHaveBeenCalledWith('/th/dashboard');
  });

  it('restores the remembered language once per tab', () => {
    const { service, location } = setup('en-US', '/');
    localStorage.setItem('wallet.language', 'th');
    service.restorePreference();
    service.restorePreference();
    expect(location.replace).toHaveBeenCalledTimes(1);
    expect(location.replace).toHaveBeenCalledWith('/th/');
  });
});

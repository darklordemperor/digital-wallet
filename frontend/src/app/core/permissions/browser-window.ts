import { DOCUMENT } from '@angular/common';
import { InjectionToken, inject } from '@angular/core';

/** The global window, injectable so tests can hand in a fake with or without each Browser API. */
export const BROWSER_WINDOW = new InjectionToken<Window | null>('BROWSER_WINDOW', {
  providedIn: 'root',
  factory: () => inject(DOCUMENT).defaultView,
});

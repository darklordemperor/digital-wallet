import { Injectable, LOCALE_ID, inject } from '@angular/core';
import { BROWSER_WINDOW } from '../permissions/browser-window';

export type AppLanguage = 'en' | 'th';

const STORAGE_KEY = 'wallet.language';
const REDIRECT_GUARD = 'wallet.languageRedirected';

/**
 * Angular built-in i18n builds one bundle per language: English at "/", Thai under "/th/". Switching
 * language therefore loads the other build at the same route. Only the path is carried over: query
 * strings and fragments (which could hold one-time links) are dropped, and the session lives in
 * same-origin storage, so no secret travels in the URL.
 */
@Injectable({ providedIn: 'root' })
export class LocaleService {
  private readonly win = inject(BROWSER_WINDOW);
  readonly current: AppLanguage = inject(LOCALE_ID).toLowerCase().startsWith('th') ? 'th' : 'en';

  switchTo(language: AppLanguage): void {
    this.remember(language);
    if (language !== this.current) {
      this.win?.location.assign(this.urlFor(language));
    }
  }

  /** On startup: open the build the user chose last time (once per tab, so it can never loop). */
  restorePreference(): void {
    const preferred = this.read();
    const session = this.sessionStorage();
    if (!preferred || preferred === this.current || session?.getItem(REDIRECT_GUARD)) {
      return;
    }
    session?.setItem(REDIRECT_GUARD, '1');
    this.win?.location.replace(this.urlFor(preferred));
  }

  urlFor(language: AppLanguage): string {
    const path = this.win?.location.pathname ?? '/';
    const route = path.replace(/^\/th(?=\/|$)/, '') || '/';
    return language === 'th' ? `/th${route === '/' ? '/' : route}` : route;
  }

  private remember(language: AppLanguage): void {
    try {
      this.win?.localStorage.setItem(STORAGE_KEY, language);
    } catch {
      // storage disabled: the choice just is not remembered
    }
  }

  private read(): AppLanguage | null {
    try {
      const value = this.win?.localStorage.getItem(STORAGE_KEY);
      return value === 'th' || value === 'en' ? value : null;
    } catch {
      return null;
    }
  }

  private sessionStorage(): Storage | null {
    try {
      return this.win?.sessionStorage ?? null;
    } catch {
      return null;
    }
  }
}

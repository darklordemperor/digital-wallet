import { Injectable, inject } from '@angular/core';
import { BROWSER_WINDOW } from './browser-window';

/**
 * What this browser can do, by feature detection per API (never by user agent). Detection only: nothing
 * here asks for a permission. Several APIs exist only in a secure context (https or localhost).
 */
export type BrowserCapability =
  'download' | 'saveFilePicker' | 'share' | 'shareFiles' | 'notifications' | 'permissionsApi';

@Injectable({ providedIn: 'root' })
export class BrowserCapabilityService {
  private readonly win = inject(BROWSER_WINDOW);

  get secureContext(): boolean {
    return this.win?.isSecureContext === true;
  }

  supports(capability: BrowserCapability): boolean {
    const win = this.win as (Window & Record<string, unknown>) | null;
    if (!win) {
      return false;
    }
    const nav = win.navigator as Navigator & Record<string, unknown>;
    switch (capability) {
      case 'download':
        // <a download> + Blob URLs: no permission needed, the browser may ask where to save.
        return typeof (win['URL'] as typeof URL | undefined)?.createObjectURL === 'function';
      case 'saveFilePicker':
        return this.secureContext && typeof win['showSaveFilePicker'] === 'function';
      case 'share':
        return this.secureContext && typeof nav?.share === 'function';
      case 'shareFiles':
        return this.secureContext && typeof nav?.canShare === 'function';
      case 'notifications':
        return this.secureContext && typeof win['Notification'] === 'function';
      case 'permissionsApi':
        return typeof (nav?.permissions as Permissions | undefined)?.query === 'function';
    }
  }
}

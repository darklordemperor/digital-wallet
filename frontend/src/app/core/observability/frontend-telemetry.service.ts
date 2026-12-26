import { DOCUMENT } from '@angular/common';
import { DestroyRef, Injectable, inject } from '@angular/core';
import { NavigationEnd, Router } from '@angular/router';
import { filter } from 'rxjs';

export interface FaroPayload {
  meta: {
    app: { name: string; environment: string };
    page: { url: string };
    browser: { userAgent: string; language: string };
  };
  logs?: readonly {
    timestamp: string;
    level: 'info' | 'warn' | 'error';
    message: string;
    context?: Record<string, string>;
  }[];
  exceptions?: readonly {
    timestamp: string;
    type: string;
    value: string;
    stacktrace?: { frames: readonly { filename: string; function: string }[] };
  }[];
  measurements?: readonly {
    timestamp: string;
    type: string;
    values: Record<string, number>;
  }[];
  events?: readonly {
    timestamp: string;
    name: string;
    domain: string;
    attributes?: Record<string, string>;
  }[];
}

const FARO_ENDPOINT = '/telemetry/faro';
const APP_NAME = 'digital-wallet-frontend';

/**
 * Lightweight Grafana Faro-compatible browser telemetry (zero external SDK dependency).
 * Captures Core Web Vitals (TTFB, LCP, CLS, INP), route views, and unhandled JS exceptions,
 * sending them to same-origin `/telemetry/faro` (proxied by nginx to Grafana Alloy `faro.receiver` -> Loki).
 * Fails silently when the optional observability stack is not running.
 */
@Injectable({ providedIn: 'root' })
export class FrontendTelemetryService {
  private readonly document = inject(DOCUMENT);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);

  private started = false;
  private clsValue = 0;
  private observers: PerformanceObserver[] = [];

  start(): void {
    const win = this.document.defaultView;
    if (this.started || !win || this.isTestRuntime(win)) {
      return;
    }
    this.started = true;

    this.observeRouteViews();
    this.observeWebVitals(win);

    this.destroyRef.onDestroy(() => {
      for (const observer of this.observers) {
        observer.disconnect();
      }
      this.observers = [];
    });
  }

  recordError(error: unknown, source = 'global-error-handler'): void {
    const win = this.document.defaultView;
    if (!win || this.isTestRuntime(win)) {
      return;
    }
    const err = error instanceof Error ? error : new Error(String(error ?? 'Unknown error'));
    const timestamp = new Date().toISOString();
    this.send({
      meta: this.buildMeta(win),
      exceptions: [
        {
          timestamp,
          type: err.name || 'Error',
          value: this.redact(err.message),
          stacktrace: err.stack
            ? {
                frames: err.stack
                  .split('\n')
                  .slice(1, 8)
                  .map((line) => ({ filename: this.redact(line.trim()), function: source })),
              }
            : undefined,
        },
      ],
    });
  }

  recordEvent(name: string, attributes?: Record<string, string>): void {
    const win = this.document.defaultView;
    if (!win || this.isTestRuntime(win)) {
      return;
    }
    this.send({
      meta: this.buildMeta(win),
      events: [
        {
          timestamp: new Date().toISOString(),
          name,
          domain: 'browser',
          attributes,
        },
      ],
    });
  }

  recordMeasurement(type: string, values: Record<string, number>): void {
    const win = this.document.defaultView;
    if (!win || this.isTestRuntime(win)) {
      return;
    }
    this.send({
      meta: this.buildMeta(win),
      measurements: [
        {
          timestamp: new Date().toISOString(),
          type,
          values,
        },
      ],
    });
  }

  private observeRouteViews(): void {
    const sub = this.router.events
      .pipe(filter((e): e is NavigationEnd => e instanceof NavigationEnd))
      .subscribe((event) => {
        // Links from emails have a secret behind the #.
        const cleanPath = event.urlAfterRedirects.split(/[?#]/)[0] || '/';
        this.recordEvent('page_view', { path: cleanPath });
      });
    this.destroyRef.onDestroy(() => sub.unsubscribe());
  }

  private observeWebVitals(win: Window): void {
    if (typeof PerformanceObserver === 'undefined') {
      return;
    }

    // TTFB from Navigation Timing API
    const navEntries = win.performance?.getEntriesByType?.('navigation') as
      PerformanceNavigationTiming[] | undefined;
    const nav = navEntries?.[0];
    if (nav && nav.responseStart > 0) {
      this.recordMeasurement('web-vitals', { ttfb: Math.round(nav.responseStart) });
    }

    this.observe('largest-contentful-paint', (entries) => {
      const last = entries[entries.length - 1];
      if (last) {
        this.recordMeasurement('web-vitals', { lcp: Math.round(last.startTime) });
      }
    });

    this.observe('layout-shift', (entries) => {
      for (const entry of entries) {
        const shift = entry as PerformanceEntry & { hadRecentInput?: boolean; value?: number };
        if (!shift.hadRecentInput && typeof shift.value === 'number') {
          this.clsValue += shift.value;
        }
      }
    });

    this.observe('event', (entries) => {
      let maxDuration = 0;
      for (const entry of entries) {
        if (entry.duration > maxDuration) {
          maxDuration = entry.duration;
        }
      }
      if (maxDuration >= 40) {
        this.recordMeasurement('web-vitals', { inp: Math.round(maxDuration) });
      }
    });

    const onHidden = () => {
      if (this.document.visibilityState === 'hidden' && this.clsValue > 0) {
        this.recordMeasurement('web-vitals', { cls: Number(this.clsValue.toFixed(4)) });
      }
    };
    this.document.addEventListener('visibilitychange', onHidden);
    this.destroyRef.onDestroy(() =>
      this.document.removeEventListener('visibilitychange', onHidden),
    );
  }

  private observe(type: string, callback: (entries: readonly PerformanceEntry[]) => void): void {
    try {
      const observer = new PerformanceObserver((list) => callback(list.getEntries()));
      observer.observe({ type, buffered: true });
      this.observers.push(observer);
    } catch {
      // Unsupported entry type in this browser; skip silently.
    }
  }

  private buildMeta(win: Window): FaroPayload['meta'] {
    const pathname = win.location?.pathname ?? '/';
    return {
      app: { name: APP_NAME, environment: 'browser' },
      page: { url: pathname },
      browser: {
        userAgent: win.navigator?.userAgent ?? 'unknown',
        language: win.navigator?.language ?? 'en',
      },
    };
  }

  private redact(input: string): string {
    return (
      input
        .replace(/eyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+/g, '[redacted-jwt]')
        // With limits: without them, a long text without "@" would take quadratic time.
        .replace(
          /[\w.%+-]{1,64}@[A-Za-z0-9-]{1,63}(?:\.[A-Za-z0-9-]{1,63}){1,8}/g,
          '[redacted-email]',
        )
    );
  }

  private send(payload: FaroPayload): void {
    const win = this.document.defaultView;
    if (!win) {
      return;
    }
    const body = JSON.stringify(payload);
    try {
      if (typeof win.navigator?.sendBeacon === 'function') {
        const blob = new Blob([body], { type: 'application/json' });
        win.navigator.sendBeacon(FARO_ENDPOINT, blob);
        return;
      }
      if (typeof win.fetch === 'function') {
        void win
          .fetch(FARO_ENDPOINT, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body,
            keepalive: true,
          })
          .catch(() => undefined);
      }
    } catch {
      // Telemetry must never disrupt the user experience.
    }
  }

  private isTestRuntime(win: Window): boolean {
    const ua = win.navigator?.userAgent ?? '';
    return /jsdom/i.test(ua);
  }
}

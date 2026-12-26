import { DOCUMENT } from '@angular/common';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { vi } from 'vitest';
import { FrontendTelemetryService } from './frontend-telemetry.service';

describe('FrontendTelemetryService', () => {
  it('sends redacted Faro-compatible error payloads via sendBeacon', async () => {
    const sendBeacon = vi.fn().mockReturnValue(true);
    const fakeDoc = {
      visibilityState: 'visible',
      addEventListener: vi.fn(),
      removeEventListener: vi.fn(),
      defaultView: {
        location: { pathname: '/transfer' },
        navigator: { userAgent: 'Mozilla/5.0 Chrome/130', language: 'en-US', sendBeacon },
        performance: { getEntriesByType: () => [] },
      },
    };

    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: DOCUMENT, useValue: fakeDoc }],
    });

    const service = TestBed.inject(FrontendTelemetryService);
    service.recordError(
      new Error('Failed for alice@wallet.demo with eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIn0.sig'),
    );

    expect(sendBeacon).toHaveBeenCalledTimes(1);
    const [url, blob] = sendBeacon.mock.calls[0] as [string, Blob];
    expect(url).toBe('/telemetry/faro');
    const parsed = JSON.parse(await blob.text());
    expect(parsed.meta.app.name).toBe('digital-wallet-frontend');
    expect(parsed.meta.page.url).toBe('/transfer');
    expect(parsed.exceptions[0].value).toBe('Failed for [redacted-email] with [redacted-jwt]');
  });

  it('sends Web Vitals measurements and custom events', async () => {
    const sendBeacon = vi.fn().mockReturnValue(true);
    const fakeDoc = {
      visibilityState: 'visible',
      addEventListener: vi.fn(),
      removeEventListener: vi.fn(),
      defaultView: {
        location: { pathname: '/dashboard' },
        navigator: { userAgent: 'Mozilla/5.0 Chrome/130', language: 'th-TH', sendBeacon },
        performance: { getEntriesByType: () => [] },
      },
    };

    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: DOCUMENT, useValue: fakeDoc }],
    });

    const service = TestBed.inject(FrontendTelemetryService);
    service.recordMeasurement('web-vitals', { lcp: 820, cls: 0.01 });
    service.recordEvent('page_view', { path: '/dashboard' });

    expect(sendBeacon).toHaveBeenCalledTimes(2);
    const vitals = JSON.parse(await (sendBeacon.mock.calls[0][1] as Blob).text());
    expect(vitals.measurements[0].type).toBe('web-vitals');
    expect(vitals.measurements[0].values).toEqual({ lcp: 820, cls: 0.01 });

    const evt = JSON.parse(await (sendBeacon.mock.calls[1][1] as Blob).text());
    expect(evt.events[0].name).toBe('page_view');
    expect(evt.events[0].attributes).toEqual({ path: '/dashboard' });
  });

  it('stays silent inside jsdom unit test runtime', () => {
    TestBed.configureTestingModule({ providers: [provideRouter([])] });
    const service = TestBed.inject(FrontendTelemetryService);
    expect(() => service.start()).not.toThrow();
    expect(() => service.recordError(new Error('test'))).not.toThrow();
  });
});

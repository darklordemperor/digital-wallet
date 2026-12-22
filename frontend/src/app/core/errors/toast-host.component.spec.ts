import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { ConnectivityService } from './connectivity.service';
import { ToastHostComponent } from './toast-host.component';
import { ToastService } from './toast.service';

describe('ToastHostComponent', () => {
  const online = signal(true);
  let fixture: ComponentFixture<ToastHostComponent>;
  let toasts: ToastService;

  const find = (testId: string): HTMLElement | null =>
    fixture.nativeElement.querySelector(`[data-testid="${testId}"]`);

  beforeEach(() => {
    vi.useFakeTimers();
    online.set(true);
    TestBed.configureTestingModule({
      providers: [{ provide: ConnectivityService, useValue: { online } }],
    });
    toasts = TestBed.inject(ToastService);
    fixture = TestBed.createComponent(ToastHostComponent);
    fixture.detectChanges();
  });

  afterEach(() => {
    fixture.destroy();
    vi.useRealTimers();
  });

  it('shows the offline banner only while offline', () => {
    expect(find('offline-banner')).toBeNull();
    online.set(false);
    fixture.detectChanges();
    expect(find('offline-banner')?.textContent).toContain('You are offline');
  });

  it('shows the request reference and lets the user dismiss a toast', () => {
    toasts.show('error', 'Transfer failed', 'req-42');
    fixture.detectChanges();
    const toast = find('error-toast');
    expect(toast?.textContent).toContain('Transfer failed');
    expect(toast?.textContent).toContain('req-42');

    toast?.querySelector('button')?.click();
    fixture.detectChanges();
    expect(find('error-toast')).toBeNull();
  });

  it('counts the rate limit down and clears it at zero', () => {
    toasts.rateLimited(2);
    fixture.detectChanges();
    fixture.detectChanges();
    expect(find('rate-limit-banner')?.textContent).toContain('Try again in 2 s');

    vi.advanceTimersByTime(1000);
    fixture.detectChanges();
    expect(find('rate-limit-banner')?.textContent).toContain('Try again in 1 s');

    vi.advanceTimersByTime(1000);
    fixture.detectChanges();
    expect(find('rate-limit-banner')).toBeNull();
    expect(toasts.rateLimitedUntil()).toBeNull();
  });
});

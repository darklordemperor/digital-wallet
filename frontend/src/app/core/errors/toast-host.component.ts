import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  effect,
  inject,
  signal,
} from '@angular/core';
import { ConnectivityService } from './connectivity.service';
import { ToastService } from './toast.service';

/** Offline banner, rate-limit countdown and error toasts, on every route (rendered by the root component). */
@Component({
  selector: 'app-toast-host',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (!connectivity.online()) {
      <div
        role="alert"
        data-testid="offline-banner"
        class="fixed top-0 inset-x-0 z-[60] bg-amber-100 text-amber-900 border-b border-amber-300 text-sm font-medium text-center py-2 px-4"
        i18n="@@toast-host.you-are-offline-changes-will-not"
      >
        You are offline. Changes will not be saved until the connection is back.
      </div>
    }
    @if (rateLimitSeconds() > 0) {
      <div
        role="status"
        aria-live="polite"
        data-testid="rate-limit-banner"
        class="fixed bottom-24 md:bottom-6 left-1/2 -translate-x-1/2 z-[60] bg-slate-900 text-white text-sm rounded-xl shadow-lg px-4 py-2"
      >
        Too many requests. Try again in {{ rateLimitSeconds() }} s.
      </div>
    }
    <div
      class="fixed top-4 right-4 z-[60] flex flex-col gap-2 w-[calc(100%-2rem)] max-w-sm"
      aria-live="assertive"
    >
      @for (toast of toasts.toasts(); track toast.id) {
        <div
          role="alert"
          data-testid="error-toast"
          class="bg-white border shadow-lg rounded-2xl p-4 flex items-start justify-between gap-3"
          [class.border-rose-200]="toast.kind === 'error'"
          [class.border-slate-200]="toast.kind !== 'error'"
        >
          <div class="text-sm">
            <p [class.text-rose-800]="toast.kind === 'error'" class="font-medium text-slate-900">
              {{ toast.message }}
            </p>
            @if (toast.requestId) {
              <p class="mt-1 text-xs text-slate-600">
                <ng-container i18n="@@toast-host.reference">Reference:</ng-container>
                <span class="font-mono select-all">{{ toast.requestId }}</span>
              </p>
            }
          </div>
          <button
            type="button"
            (click)="toasts.dismiss(toast.id)"
            aria-label="Dismiss message"
            i18n-aria-label="@@toast-host.dismiss-message"
            class="text-slate-600 hover:text-slate-900 text-sm font-semibold px-1.5 py-0.5 cursor-pointer"
          >
            ✕
          </button>
        </div>
      }
    </div>
  `,
})
export class ToastHostComponent {
  protected readonly toasts = inject(ToastService);
  protected readonly connectivity = inject(ConnectivityService);

  private readonly now = signal(Date.now());
  protected readonly rateLimitSeconds = computed(() => {
    const until = this.toasts.rateLimitedUntil();
    return until === null ? 0 : Math.max(0, Math.ceil((until - this.now()) / 1000));
  });

  constructor() {
    let timer: ReturnType<typeof setInterval> | null = null;
    // Tick only while a cool-down is running.
    effect(() => {
      const until = this.toasts.rateLimitedUntil();
      if (until !== null && timer === null) {
        this.now.set(Date.now());
        timer = setInterval(() => {
          this.now.set(Date.now());
          if (this.rateLimitSeconds() === 0) {
            this.toasts.clearRateLimit();
            if (timer !== null) {
              clearInterval(timer);
              timer = null;
            }
          }
        }, 1000);
      }
    });
    inject(DestroyRef).onDestroy(() => {
      if (timer !== null) {
        clearInterval(timer);
      }
    });
  }
}

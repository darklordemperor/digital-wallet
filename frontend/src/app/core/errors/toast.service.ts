import { Injectable, computed, signal } from '@angular/core';
import { HttpErrorInfo, describeHttpError, isHandledGlobally } from './http-error';

export type ToastKind = 'error' | 'info' | 'success';

export interface Toast {
  id: number;
  kind: ToastKind;
  message: string;
  /** Shown so the user can quote it to support; matches the backend log line. */
  requestId: string | null;
}

const AUTO_DISMISS_MS = 8000;
const DEDUPE_WINDOW_MS = 4000;
const MAX_TOASTS = 4;

/** App-wide toasts, the offline flag and the rate-limit cool-down, shown by ToastHostComponent. */
@Injectable({ providedIn: 'root' })
export class ToastService {
  private readonly toastsSignal = signal<Toast[]>([]);
  private readonly rateLimitedUntilSignal = signal<number | null>(null);
  private readonly lastShown = new Map<string, number>();
  private nextId = 1;

  readonly toasts = this.toastsSignal.asReadonly();
  /** Epoch ms until which the server asked us to back off (429 `Retry-After`). */
  readonly rateLimitedUntil = this.rateLimitedUntilSignal.asReadonly();
  readonly hasToasts = computed(() => this.toastsSignal().length > 0);

  show(kind: ToastKind, message: string, requestId: string | null = null): void {
    const key = `${kind}|${message}`;
    const now = Date.now();
    const last = this.lastShown.get(key);
    if (last !== undefined && now - last < DEDUPE_WINDOW_MS) {
      return;
    }
    this.lastShown.set(key, now);
    const toast: Toast = { id: this.nextId++, kind, message, requestId };
    this.toastsSignal.update((list) => [...list, toast].slice(-MAX_TOASTS));
    setTimeout(() => this.dismiss(toast.id), AUTO_DISMISS_MS);
  }

  error(info: Pick<HttpErrorInfo, 'message' | 'requestId'>): void {
    this.show('error', info.message, info.requestId);
  }

  /**
   * For component error callbacks: show the failure unless the error interceptor already did
   * (offline, 429, 5xx, forbidden), so the user never sees the same problem twice.
   */
  reportUnlessGlobal(err: unknown, fallback: string): void {
    if (!isHandledGlobally(err)) {
      this.error(describeHttpError(err, fallback));
    }
  }

  dismiss(id: number): void {
    this.toastsSignal.update((list) => list.filter((t) => t.id !== id));
  }

  rateLimited(retryAfterSeconds: number): void {
    const until = Date.now() + retryAfterSeconds * 1000;
    this.rateLimitedUntilSignal.update((current) => Math.max(current ?? 0, until));
  }

  clearRateLimit(): void {
    this.rateLimitedUntilSignal.set(null);
  }
}

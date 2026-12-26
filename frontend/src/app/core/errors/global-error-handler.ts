import { DOCUMENT } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { ErrorHandler, Injectable, inject } from '@angular/core';
import { FailureEntity } from '../../domain/shared/failure.entity';
import { FrontendTelemetryService } from '../observability/frontend-telemetry.service';
import { ToastService } from './toast.service';

const CHUNK_RELOAD_KEY = 'wallet.chunk-reload-at';
const CHUNK_RELOAD_COOLDOWN_MS = 60_000;

/** A lazy route chunk that no longer exists on the server (the app was redeployed while this tab was open). */
export function isChunkLoadError(error: unknown): boolean {
  const message = error instanceof Error ? `${error.name} ${error.message}` : String(error ?? '');
  return /ChunkLoadError|Loading chunk [\w-]+ failed|Failed to fetch dynamically imported module|Importing a module script failed|error loading dynamically imported module/i.test(
    message,
  );
}

/**
 * Last line of defence for errors no component handled. Reloads once after a deploy broke lazy chunks;
 * otherwise logs to the console and tells the user something went wrong instead of failing silently.
 */
@Injectable()
export class GlobalErrorHandler implements ErrorHandler {
  private readonly toasts = inject(ToastService);
  private readonly document = inject(DOCUMENT);
  private readonly telemetry = inject(FrontendTelemetryService);

  handleError(error: unknown): void {
    const unwrapped = unwrap(error);
    if (isChunkLoadError(unwrapped) && this.reloadOnce()) {
      return;
    }
    console.error(unwrapped);
    // HTTP failures (raw, or as a domain FailureEntity) are reported by errorInterceptor or by the caller.
    if (unwrapped instanceof HttpErrorResponse || unwrapped instanceof FailureEntity) {
      return;
    }
    this.telemetry.recordError(unwrapped, 'GlobalErrorHandler');
    this.toasts.show(
      'error',
      isChunkLoadError(unwrapped)
        ? 'A new version is available. Please reload the page.'
        : 'Something went wrong. Please reload the page if the problem continues.',
    );
  }

  private reloadOnce(): boolean {
    const win = this.document.defaultView;
    if (!win) {
      return false;
    }
    const last = Number(win.sessionStorage.getItem(CHUNK_RELOAD_KEY) ?? 0);
    if (Date.now() - last < CHUNK_RELOAD_COOLDOWN_MS) {
      return false; // already reloaded recently: do not loop
    }
    win.sessionStorage.setItem(CHUNK_RELOAD_KEY, String(Date.now()));
    win.location.reload();
    return true;
  }
}

function unwrap(error: unknown): unknown {
  // Errors thrown inside promises arrive wrapped as { rejection }.
  if (typeof error === 'object' && error !== null && 'rejection' in error) {
    return (error as { rejection: unknown }).rejection;
  }
  return error;
}

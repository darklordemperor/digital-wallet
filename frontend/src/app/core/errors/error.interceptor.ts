import { HttpErrorResponse, HttpInterceptorFn, HttpResponse } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, tap, throwError } from 'rxjs';
import { ConnectivityService } from './connectivity.service';
import { SILENT_ERRORS, describeHttpError } from './http-error';
import { isTimeout } from './resilience.interceptor';
import { ToastService } from './toast.service';

/**
 * Reports failures that are about the app, not about the form the user is filling in:
 * offline (status 0), rate limiting (429 + Retry-After), server errors (5xx, with the requestId to quote)
 * and 403 FORBIDDEN. Business errors (4xx with a code) are left to the component that knows the context.
 * The error is always re-thrown so callers can reset their own loading state.
 *
 * Registered after authInterceptor, so a 401 that a token refresh recovers never shows up here.
 */
export const errorInterceptor: HttpInterceptorFn = (req, next) => {
  const toasts = inject(ToastService);
  const connectivity = inject(ConnectivityService);
  const silent = req.context.get(SILENT_ERRORS);

  return next(req).pipe(
    tap((event) => {
      if (event instanceof HttpResponse) {
        connectivity.markOnline();
      }
    }),
    catchError((error: unknown) => {
      if (error instanceof HttpErrorResponse) {
        if (error.status === 0 && !isTimeout(error)) {
          connectivity.markOffline();
        } else if (error.status !== 0) {
          // Any HTTP answer proves the server is reachable; a timeout proves nothing either way.
          connectivity.markOnline();
        }
        if (!silent) {
          report(error, toasts);
        }
      }
      return throwError(() => error);
    }),
  );
};

function report(error: HttpErrorResponse, toasts: ToastService): void {
  const info = describeHttpError(error, 'Something went wrong. Please try again.');
  if (isTimeout(error)) {
    toasts.show('error', 'The server is taking too long to respond. Please try again.');
  } else if (error.status === 0) {
    toasts.show('error', info.message);
  } else if (error.status === 429) {
    toasts.rateLimited(info.retryAfterSeconds ?? 30);
  } else if (error.status >= 500) {
    toasts.error(info);
  } else if (error.status === 403 && info.code === 'FORBIDDEN') {
    toasts.error(info);
  }
}

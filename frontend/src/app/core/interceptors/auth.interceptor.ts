import { HttpErrorResponse, HttpEvent, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Observable, catchError, switchMap, throwError } from 'rxjs';
import { AuthService } from '../auth/auth.service';

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  if (req.url.startsWith('/api/v1/auth/')) {
    return next(req);
  }

  const send = (token: string): Observable<HttpEvent<unknown>> =>
    next(req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }));

  const renewAndSend = (): Observable<HttpEvent<unknown>> =>
    auth.refresh().pipe(switchMap((refreshed) => send(refreshed.accessToken)));

  const token = auth.accessToken();
  if (!token) {
    // After a reload the session is known but the token is gone.
    return auth.isAuthenticated() ? renewAndSend() : next(req);
  }
  return send(token).pipe(
    catchError((error: unknown) => {
      if (!(error instanceof HttpErrorResponse && error.status === 401 && auth.isAuthenticated())) {
        return throwError(() => error);
      }
      // Another call may have renewed the token while this one was running.
      const current = auth.accessToken();
      return current && current !== token ? send(current) : renewAndSend();
    }),
  );
};

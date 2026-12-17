import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, switchMap, throwError } from 'rxjs';
import { AuthService } from '../auth/auth.service';

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const isAuthEndpoint = req.url.startsWith('/api/v1/auth/');

  const token = auth.accessToken();
  const outgoing =
    !isAuthEndpoint && token
      ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
      : req;

  return next(outgoing).pipe(
    catchError((error: unknown) => {
      if (
        error instanceof HttpErrorResponse &&
        error.status === 401 &&
        !isAuthEndpoint &&
        auth.isAuthenticated()
      ) {
        return auth.refresh().pipe(
          switchMap((refreshed) =>
            next(
              req.clone({
                setHeaders: { Authorization: `Bearer ${refreshed.accessToken}` },
              }),
            ),
          ),
          catchError((refreshErr: unknown) => {
            auth.logout(true);
            return throwError(() => refreshErr);
          }),
        );
      }
      return throwError(() => error);
    }),
  );
};

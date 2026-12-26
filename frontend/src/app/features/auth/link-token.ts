import { inject } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';

/**
 * The token of a link in an email, `…#token=abc`. Takes it out of the address bar, so it is not in the browser history
 * and in no screenshot. Call it in an injection context.
 */
export function takeLinkToken(): string | null {
  const token = new URLSearchParams(inject(ActivatedRoute).snapshot.fragment ?? '').get('token');
  if (token) {
    void inject(Router).navigate([], { replaceUrl: true });
  }
  return token;
}

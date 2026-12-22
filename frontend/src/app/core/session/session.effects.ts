import { inject } from '@angular/core';
import { toObservable } from '@angular/core/rxjs-interop';
import { createEffect } from '@ngrx/effects';
import { distinctUntilChanged, map, startWith } from 'rxjs';
import { AuthService } from '../auth/auth.service';
import { SessionActions } from './session.actions';

/** Publishes login / logout / account switch from the AuthService signal into the store. */
export const sessionChanged = createEffect(
  (auth = inject(AuthService)) =>
    // startWith: the current user is published synchronously when effects start (toObservable alone
    // emits later), so the first page a component requests is already tagged with the right account.
    toObservable(auth.user).pipe(
      startWith(auth.user()),
      map((user) => user?.id ?? null),
      distinctUntilChanged(),
      map((userId) => SessionActions.userChanged({ userId })),
    ),
  { functional: true },
);

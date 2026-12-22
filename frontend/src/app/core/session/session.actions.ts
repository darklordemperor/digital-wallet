import { createActionGroup, props } from '@ngrx/store';

/** Logout or account switch: every feature store clears what belonged to the previous user. */
export const SessionActions = createActionGroup({
  source: 'Session',
  events: {
    'User Changed': props<{ userId: string | null }>(),
  },
});

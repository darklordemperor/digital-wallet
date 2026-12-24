import { Observable, catchError, defer, filter, map, of, repeat, take } from 'rxjs';
import { MockEmailEntity } from '../../domain/entities/mailbox/mock-email.entity';

const POLL_INTERVAL_MS = 500;
const MAX_POLLS = 40;

/**
 * The email with this reference in its subject. The notification service stores emails a moment after the request that
 * caused them, so this asks again until it is there. Completes without a value after about 20 seconds.
 */
export function waitForEmail(
  mailbox: { mockMailbox(limit?: number): Observable<readonly MockEmailEntity[]> },
  reference: string,
): Observable<MockEmailEntity> {
  return defer(() => mailbox.mockMailbox(5)).pipe(
    // A failed attempt counts as "not there yet".
    catchError(() => of([] as readonly MockEmailEntity[])),
    map((mails) => mails.find((mail) => mail.subject.includes(reference))),
    repeat({ count: MAX_POLLS, delay: POLL_INTERVAL_MS }),
    filter((mail) => mail !== undefined),
    take(1),
  );
}

import { of, throwError } from 'rxjs';
import { MockEmailEntity } from '../../domain/entities/mailbox/mock-email.entity';
import { waitForEmail } from './wait-for-email';

const email = (reference: string): MockEmailEntity => ({
  id: reference,
  to: 'alice@example.com',
  subject: `Your transfer code (ref ${reference})`,
  body: 'code',
  sentAt: '2026-12-19T01:00:00Z',
});

describe('waitForEmail', () => {
  beforeEach(() => vi.useFakeTimers());
  afterEach(() => vi.useRealTimers());

  it('asks again until the email with the reference arrives, also after an error', () => {
    const mockMailbox = vi
      .fn()
      .mockReturnValueOnce(of([email('OLD1')]))
      .mockReturnValueOnce(throwError(() => new Error('down')))
      .mockReturnValue(of([email('NEW1'), email('OLD1')]));
    const received: string[] = [];
    waitForEmail({ mockMailbox }, 'NEW1').subscribe((mail) => received.push(mail.id));

    expect(received).toEqual([]);
    vi.advanceTimersByTime(5_000);
    expect(received).toEqual(['NEW1']);
    expect(mockMailbox).toHaveBeenCalledTimes(3);
  });

  it('gives up when the email never arrives', () => {
    const mockMailbox = vi.fn().mockReturnValue(of([]));
    const complete = vi.fn();
    waitForEmail({ mockMailbox }, 'NEW1').subscribe({ complete });

    vi.advanceTimersByTime(60_000);
    expect(complete).toHaveBeenCalledOnce();
    expect(mockMailbox).toHaveBeenCalledTimes(40);
  });
});

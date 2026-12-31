import { TestBed } from '@angular/core/testing';
import { Subject, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AdminFacade } from './admin.facade';
import { ReversalState } from './reversal-state';

describe('ReversalState', () => {
  const reverseTransfer = vi.fn();
  let state: ReversalState;

  beforeEach(() => {
    reverseTransfer.mockReset();
    TestBed.configureTestingModule({
      providers: [ReversalState, { provide: AdminFacade, useValue: { reverseTransfer } }],
    });
    state = TestBed.inject(ReversalState);
  });

  it('opens the form only in the list it was started from', () => {
    state.start('t-1', 'audit-log');

    expect(state.targetIn('audit-log')).toBe('t-1');
    expect(state.targetIn('transactions')).toBeNull();
  });

  it('sends nothing without an open form or a reason', () => {
    const onReversed = vi.fn();

    state.reason.set('Fraud');
    state.confirm(onReversed);
    state.start('t-1', 'transactions');
    state.reason.set('  ');
    state.confirm(onReversed);

    expect(reverseTransfer).not.toHaveBeenCalled();
    expect(onReversed).not.toHaveBeenCalled();
  });

  it('is saving until the answer arrives, then closes and reports', () => {
    const answer = new Subject<unknown>();
    const onReversed = vi.fn();
    reverseTransfer.mockReturnValue(answer);
    state.start('t-1', 'transactions');
    state.reason.set('Fraud');

    state.confirm(onReversed);
    expect(state.saving()).toBe(true);
    expect(onReversed).not.toHaveBeenCalled();
    answer.next({});

    expect(state.saving()).toBe(false);
    expect(state.targetIn('transactions')).toBeNull();
    expect(onReversed).toHaveBeenCalledTimes(1);
  });

  it('reuses the key on a retry and takes a new one for the next reversal', () => {
    reverseTransfer.mockReturnValue(throwError(() => new Error('timeout')));
    const confirm = () => {
      state.reason.set('Fraud');
      state.confirm(vi.fn());
    };

    state.start('t-1', 'transactions');
    confirm();
    expect(state.error()).toBe('Could not reverse the transfer.');
    confirm();
    state.start('t-1', 'transactions');
    expect(state.error()).toBeNull();
    confirm();

    const keys = reverseTransfer.mock.calls.map((call) => call[2]);
    expect(keys[1]).toBe(keys[0]);
    expect(keys[2]).not.toBe(keys[0]);
  });
});

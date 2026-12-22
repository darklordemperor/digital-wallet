import { Observable } from 'rxjs';
import { TestScheduler } from 'rxjs/testing';
import { SavedRecipient } from '../../core/models/wallet.models';
import { RecipientSearchState, createRecipientSearch } from './recipient-search';

const mom = { id: '1', nickname: 'Mom' } as SavedRecipient;
const max = { id: '2', nickname: 'Max' } as SavedRecipient;

describe('createRecipientSearch (marbles)', () => {
  let scheduler: TestScheduler;
  beforeEach(() => {
    scheduler = new TestScheduler((actual, expected) => expect(actual).toEqual(expected));
  });

  const states = {
    i: { status: 'idle' } as RecipientSearchState,
    l: { status: 'loading' } as RecipientSearchState,
    m: { status: 'results', items: [mom] } as RecipientSearchState,
    x: { status: 'results', items: [max] } as RecipientSearchState,
    e: { status: 'error' } as RecipientSearchState,
    n: { status: 'empty' } as RecipientSearchState,
  };

  it('searches once after typing pauses and ignores the same text again', () => {
    scheduler.run(({ cold, hot, expectObservable }) => {
      // "m", "mo" quickly, pause; then "mo " (same after trim)
      const query = hot('a 50ms b 400ms c', { a: 'm', b: 'mo', c: 'mo ' });
      const bank = cold('z', { z: '' });
      const calls: string[] = [];
      const search = (q: string): Observable<SavedRecipient[]> => {
        calls.push(q);
        return cold('10ms r|', { r: [mom] });
      };
      const result = createRecipientSearch(query, bank, search, scheduler);
      expectObservable(result, '^ 900ms !').toBe('i 350ms l 9ms m', states);
      scheduler.flush();
      expect(calls).toEqual(['mo']);
    });
  });

  it('drops a slow old answer when a newer search starts (switchMap)', () => {
    scheduler.run(({ cold, hot, expectObservable }) => {
      const query = hot('a 400ms b', { a: 'mo', b: 'ma' });
      const bank = cold('z', { z: '' });
      const search = (q: string) =>
        q === 'mo' ? cold('500ms r|', { r: [mom] }) : cold('10ms r|', { r: [max] });
      const result = createRecipientSearch(query, bank, search, scheduler);
      expectObservable(result, '^ 1200ms !').toBe('i 299ms l 400ms l 9ms x', states);
    });
  });

  it('shows an error for one failed search and keeps searching afterwards', () => {
    scheduler.run(({ cold, hot, expectObservable }) => {
      const query = hot('a 400ms b', { a: 'boom', b: 'mom' });
      const bank = cold('z', { z: '' });
      const search = (q: string) =>
        q === 'boom'
          ? cold<SavedRecipient[]>('5ms #')
          : cold('5ms r|', { r: [] as SavedRecipient[] });
      const result = createRecipientSearch(query, bank, search, scheduler);
      expectObservable(result, '^ 900ms !').toBe('i 299ms l 4ms e 395ms l 4ms n', states);
    });
  });

  it('searches again when only the bank filter changes', () => {
    scheduler.run(({ cold, hot, expectObservable }) => {
      const query = hot('a', { a: 'mo' });
      const bank = hot('y 500ms z', { y: '', z: '014' });
      const banks: string[] = [];
      const search = (_q: string, b: string) => {
        banks.push(b);
        return cold('1ms r|', { r: [mom] });
      };
      const result = createRecipientSearch(query, bank, search, scheduler);
      expectObservable(result, '^ 900ms !').toBe('i 299ms l m 199ms l m', states);
      scheduler.flush();
      expect(banks).toEqual(['', '014']);
    });
  });
});

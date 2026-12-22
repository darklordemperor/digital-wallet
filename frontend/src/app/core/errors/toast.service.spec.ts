import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { ToastService } from './toast.service';

describe('ToastService', () => {
  let toasts: ToastService;

  beforeEach(() => {
    TestBed.configureTestingModule({});
    toasts = TestBed.inject(ToastService);
  });

  it('drops an identical message shown again within a few seconds', () => {
    toasts.show('error', 'Cannot reach the server.');
    toasts.show('error', 'Cannot reach the server.');
    toasts.show('error', 'Another problem.');

    expect(toasts.toasts().map((t) => t.message)).toEqual([
      'Cannot reach the server.',
      'Another problem.',
    ]);
  });

  it('reportUnlessGlobal shows business errors but not ones the interceptor already reported', () => {
    toasts.reportUnlessGlobal(new HttpErrorResponse({ status: 500 }), 'Could not load.');
    expect(toasts.toasts()).toHaveLength(0);

    toasts.reportUnlessGlobal(
      new HttpErrorResponse({
        status: 404,
        error: { code: 'WALLET_NOT_FOUND', detail: 'Wallet not found.' },
      }),
      'Could not load.',
    );
    expect(toasts.toasts()[0].message).toBe('Wallet not found.');
  });

  it('keeps the latest rate-limit deadline', () => {
    toasts.rateLimited(30);
    const first = toasts.rateLimitedUntil()!;
    toasts.rateLimited(5);

    expect(toasts.rateLimitedUntil()).toBe(first);
    toasts.clearRateLimit();
    expect(toasts.rateLimitedUntil()).toBeNull();
  });

  it('dismisses by id', () => {
    toasts.show('info', 'Saved');
    toasts.dismiss(toasts.toasts()[0].id);

    expect(toasts.toasts()).toHaveLength(0);
  });
});

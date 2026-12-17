import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { WalletApiService } from './wallet-api.service';

describe('WalletApiService', () => {
  let api: WalletApiService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    api = TestBed.inject(WalletApiService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('sends the Idempotency-Key header on top-up', () => {
    api.topup(500, 'topup-key-1').subscribe();

    const req = http.expectOne('/api/v1/topups');
    expect(req.request.method).toBe('POST');
    expect(req.request.headers.get('Idempotency-Key')).toBe('topup-key-1');
    expect(req.request.body).toEqual({ amount: 500 });
    req.flush({});
  });

  it('trims the transfer note and sends null for a blank note', () => {
    api.transfer('bob@example.com', 100, '   ', 'transfer-key-1').subscribe();

    const req = http.expectOne('/api/v1/transfers');
    expect(req.request.headers.get('Idempotency-Key')).toBe('transfer-key-1');
    expect(req.request.body).toEqual({
      recipientEmail: 'bob@example.com',
      amount: 100,
      note: null,
    });
    req.flush({});

    api.transfer('bob@example.com', 100, '  Lunch ', 'transfer-key-2').subscribe();
    const second = http.expectOne('/api/v1/transfers');
    expect(second.request.body.note).toBe('Lunch');
    second.flush({});
  });

  it('only sends the transaction filters that are set', () => {
    api.getTransactions({ type: 'TOPUP', from: '2026-12-01T00:00:00Z' }).subscribe();

    const req = http.expectOne((r) => r.url === '/api/v1/transactions');
    expect(req.request.params.get('page')).toBe('0');
    expect(req.request.params.get('size')).toBe('20');
    expect(req.request.params.get('type')).toBe('TOPUP');
    expect(req.request.params.get('from')).toBe('2026-12-01T00:00:00Z');
    expect(req.request.params.has('to')).toBe(false);
    req.flush({ items: [], page: 0, size: 20, totalElements: 0, totalPages: 0 });
  });

  it('generates prefixed, unique idempotency keys', () => {
    const first = api.generateIdempotencyKey('transfer');
    const second = api.generateIdempotencyKey('transfer');

    expect(first.startsWith('transfer-')).toBe(true);
    expect(first).not.toBe(second);
  });
});

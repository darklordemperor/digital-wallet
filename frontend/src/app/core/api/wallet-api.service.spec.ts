import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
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

  afterEach(() => {
    vi.unstubAllGlobals();
    http.verify();
  });

  it('sends the Idempotency-Key header on top-up', () => {
    api.topup(500, 'topup-key-1').subscribe();

    const req = http.expectOne('/api/v1/topups');
    expect(req.request.method).toBe('POST');
    expect(req.request.headers.get('Idempotency-Key')).toBe('topup-key-1');
    expect(req.request.body).toEqual({ amount: 500 });
    req.flush({});
  });

  it('trims the transfer note and sends null for a blank note', () => {
    api
      .transfer({ type: 'PROMPTPAY_PHONE', value: '0812345678' }, 100, '   ', 'transfer-key-1')
      .subscribe();

    const req = http.expectOne('/api/v1/transfers');
    expect(req.request.headers.get('Idempotency-Key')).toBe('transfer-key-1');
    expect(req.request.body).toEqual({
      recipient: { type: 'PROMPTPAY_PHONE', value: '0812345678' },
      amount: 100,
      note: null,
    });
    req.flush({});

    api
      .transfer({ type: 'PROMPTPAY_PHONE', value: '0812345678' }, 100, '  Lunch ', 'transfer-key-2')
      .subscribe();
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

  it('requests the CSV export as a blob with filters but without paging', () => {
    let received: Blob | undefined;
    api
      .exportTransactionsCsv({ type: 'TRANSFER_OUT', to: '2026-12-31T23:59:59.999Z' })
      .subscribe((blob) => (received = blob));

    const req = http.expectOne((r) => r.url === '/api/v1/transactions/export.csv');
    expect(req.request.responseType).toBe('blob');
    expect(req.request.params.get('type')).toBe('TRANSFER_OUT');
    expect(req.request.params.get('to')).toBe('2026-12-31T23:59:59.999Z');
    expect(req.request.params.has('page')).toBe(false);
    req.flush(new Blob(['created_at\r\n'], { type: 'text/csv' }));
    expect(received).toBeInstanceOf(Blob);
  });

  it('generates prefixed, unique idempotency keys', () => {
    const first = api.generateIdempotencyKey('transfer');
    const second = api.generateIdempotencyKey('transfer');

    expect(first.startsWith('transfer-')).toBe(true);
    expect(first).not.toBe(second);
  });

  it('uses 16 bytes of Web Crypto randomness when randomUUID is unavailable', () => {
    vi.stubGlobal('crypto', { getRandomValues: (bytes: Uint8Array) => bytes.fill(10) });
    expect(api.generateIdempotencyKey('tx')).toBe('tx-' + '0a'.repeat(16));
  });

  it('refuses to generate a payment key without a secure random source', () => {
    vi.stubGlobal('crypto', undefined);
    expect(() => api.generateIdempotencyKey('tx')).toThrow('Web Crypto');
  });
});

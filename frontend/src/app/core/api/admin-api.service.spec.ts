import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Observable } from 'rxjs';
import { AdminApiService } from './admin-api.service';

describe('AdminApiService', () => {
  let api: AdminApiService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    api = TestBed.inject(AdminApiService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  type Call = [string, (api: AdminApiService) => Observable<unknown>, string, string];

  it.each<Call>([
    [
      'wallets with trimmed filters',
      (a) => a.listWallets({ email: ' a@b.c ', status: 'FROZEN', page: 2, size: 5 }),
      'GET',
      '/api/v1/admin/wallets?page=2&size=5&email=a@b.c&status=FROZEN',
    ],
    [
      'wallets without blank filters',
      (a) => a.listWallets({ email: '  ', status: '' }),
      'GET',
      '/api/v1/admin/wallets?page=0&size=20',
    ],
    [
      'audit logs',
      (a) => a.listAuditLogs({ action: 'TOPUP', entityId: 'e-1' }),
      'GET',
      '/api/v1/admin/audit-logs?page=0&size=20&action=TOPUP&entityId=e-1',
    ],
    [
      'transactions',
      (a) => a.listTransactions({ email: ' x ', type: 'TOPUP' }),
      'GET',
      '/api/v1/admin/transactions?page=0&size=20&email=x&type=TOPUP',
    ],
    ['webhooks', (a) => a.listWebhooks(1), 'GET', '/api/v1/admin/webhooks?page=1&size=10'],
    [
      'risk alerts',
      (a) => a.listRiskAlerts({ status: 'OPEN' }),
      'GET',
      '/api/v1/admin/risk-alerts?page=0&size=20&status=OPEN',
    ],
    ['statement jobs', (a) => a.statementJobs(), 'GET', '/api/v1/admin/statement-jobs'],
    [
      'statement job run',
      (a) => a.runStatementJob('2026-11'),
      'POST',
      '/api/v1/admin/statement-jobs?month=2026-11',
    ],
    ['reconciliation', (a) => a.runReconciliation(), 'POST', '/api/v1/admin/reconciliation'],
    [
      'webhook retry with an escaped id',
      (a) => a.retryWebhook('a/b'),
      'POST',
      '/api/v1/admin/webhooks/a%2Fb/retry',
    ],
    [
      'risk alert dismissal',
      (a) => a.dismissRiskAlert('r-1'),
      'POST',
      '/api/v1/admin/risk-alerts/r-1/dismiss',
    ],
    [
      'freeze from a risk alert',
      (a) => a.freezeFromRiskAlert('r-1'),
      'POST',
      '/api/v1/admin/risk-alerts/r-1/freeze',
    ],
  ])('requests %s', (_name, call, method, url) => {
    let received: unknown;
    call(api).subscribe((value) => (received = value));
    const req = http.expectOne(
      (r) => decodeURIComponent(r.urlWithParams) === decodeURIComponent(url),
    );
    expect(req.request.method).toBe(method);
    expect(req.request.urlWithParams.includes('a/b')).toBe(false);
    req.flush({ ok: true });
    expect(received).toEqual({ ok: true });
  });

  it('sends a trimmed reason with status and limit changes', () => {
    api.changeWalletStatus('w-1', 'FROZEN', ' fraud ').subscribe();
    const status = http.expectOne('/api/v1/admin/wallets/w-1/status');
    expect(status.request.method).toBe('PATCH');
    expect(status.request.body).toEqual({ status: 'FROZEN', reason: 'fraud' });
    status.flush({});

    api.changeDailyLimit('w-1', null, ' reset ').subscribe();
    const limit = http.expectOne('/api/v1/admin/wallets/w-1/daily-limit');
    expect(limit.request.method).toBe('PUT');
    expect(limit.request.body).toEqual({ dailyLimit: null, reason: 'reset' });
    limit.flush({});
  });

  it('sends the caller-owned idempotency key when reversing a transfer', () => {
    api.reverseTransfer('t-1', ' wrong recipient ', 'reversal-key-1').subscribe();
    const req = http.expectOne('/api/v1/admin/transfers/t-1/reversal');
    expect(req.request.headers.get('Idempotency-Key')).toBe('reversal-key-1');
    expect(req.request.body).toEqual({ reason: 'wrong recipient' });
    req.flush({});
  });
});

import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, Subject, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AdminWallet, Page } from '../../core/models/wallet.models';
import { AdminApiService } from '../../core/api/admin-api.service';
import { AdminComponent } from './admin.component';

describe('AdminComponent', () => {
  const wallet: AdminWallet = {
    walletId: 'w-1',
    userId: 'u-1',
    email: 'alice@example.com',
    fullName: 'Alice',
    role: 'USER',
    balance: 500,
    currency: 'THB',
    status: 'ACTIVE',
    dailyTransferLimit: null,
    updatedAt: '2026-12-18T00:00:00Z',
  };
  const walletPage: Page<AdminWallet> = {
    items: [wallet],
    page: 0,
    size: 10,
    totalElements: 1,
    totalPages: 1,
  };

  const alert = {
    id: 'a-1',
    userEmail: 'alice@example.com',
    severity: 'HIGH',
    ruleCode: 'VELOCITY_BURST',
    summary: '4 transfers in 60 seconds',
    status: 'OPEN',
    createdAt: '2026-12-18T00:00:00Z',
  };
  const webhook = {
    id: 'wh-1',
    eventId: 'evt_1',
    eventType: 'payment_intent.failed',
    httpStatus: 200,
    deliveryStatus: 'DELIVERED',
    attemptCount: 1,
    errorMessage: 'Card declined.',
    createdAt: '2026-12-18T00:00:00Z',
    updatedAt: '2026-12-18T00:00:00Z',
  };
  const transfer = {
    entryId: 'e-1',
    referenceId: 't-1',
    userEmail: 'alice@example.com',
    counterpartyEmail: 'bob@example.com',
    entryType: 'TRANSFER_OUT',
    direction: 'DEBIT',
    amount: 200,
    note: null,
    transferStatus: 'COMPLETED',
    createdAt: '2026-12-18T00:00:00Z',
  };
  const transferLog = {
    id: 'log-1',
    actorEmail: 'alice@example.com',
    action: 'TRANSFER_COMPLETED',
    entityType: 'TRANSFER',
    entityId: 't-1',
    metadata: {},
    createdAt: '2026-12-18T00:00:00Z',
  };

  let api: {
    listWallets: ReturnType<typeof vi.fn>;
    listAuditLogs: ReturnType<typeof vi.fn>;
    listRiskAlerts: ReturnType<typeof vi.fn>;
    listWebhooks: ReturnType<typeof vi.fn>;
    listTransactions: ReturnType<typeof vi.fn>;
    changeWalletStatus: ReturnType<typeof vi.fn>;
    changeDailyLimit: ReturnType<typeof vi.fn>;
    runReconciliation: ReturnType<typeof vi.fn>;
    statementJobs: ReturnType<typeof vi.fn>;
    runStatementJob: ReturnType<typeof vi.fn>;
    reverseTransfer: ReturnType<typeof vi.fn>;
    dismissRiskAlert: ReturnType<typeof vi.fn>;
    freezeFromRiskAlert: ReturnType<typeof vi.fn>;
    retryWebhook: ReturnType<typeof vi.fn>;
  };

  beforeEach(async () => {
    api = {
      listWallets: vi.fn(() => of(walletPage)),
      listAuditLogs: vi.fn(() =>
        of({ items: [], page: 0, size: 10, totalElements: 0, totalPages: 0 }),
      ),
      listRiskAlerts: vi.fn(() =>
        of({ items: [], page: 0, size: 10, totalElements: 0, totalPages: 0 }),
      ),
      listWebhooks: vi.fn(() =>
        of({ items: [], page: 0, size: 10, totalElements: 0, totalPages: 0 }),
      ),
      listTransactions: vi.fn(() =>
        of({ items: [], page: 0, size: 10, totalElements: 0, totalPages: 0 }),
      ),
      changeWalletStatus: vi.fn(() =>
        of({ walletId: 'w-1', status: 'FROZEN', updatedAt: '2026-12-18T01:00:00Z' }),
      ),
      reverseTransfer: vi.fn(() => of({ reversalId: 'r-1', transferId: 't-1', amount: 200 })),
      dismissRiskAlert: vi.fn(() => of({ ...alert, status: 'DISMISSED' })),
      freezeFromRiskAlert: vi.fn(() => of({ ...alert, status: 'ACTIONED' })),
      retryWebhook: vi.fn(() => of({ ...webhook, attemptCount: 2 })),
      statementJobs: vi.fn(() => of([])),
      runStatementJob: vi.fn(() => of({})),
      runReconciliation: vi.fn(() =>
        of({
          checkedAt: '2026-12-18T01:00:00Z',
          walletsChecked: 3,
          mismatchCount: 1,
          mismatches: [{ walletId: 'w-9', walletBalance: 150, ledgerBalance: 100 }],
          invariants: [
            { name: 'TRANSFER_PAIRS', description: 'pairs', violations: 0 },
            { name: 'SYSTEM_TOTAL', description: 'total', violations: 1 },
          ],
          totalWalletBalance: 250,
          totalTopups: 200,
        }),
      ),
      changeDailyLimit: vi.fn(() =>
        of({
          dailyLimit: 2000,
          customLimit: true,
          usedToday: 0,
          remainingToday: 2000,
          resetsAt: '2026-12-18T17:00:00Z',
        }),
      ),
    };
    await TestBed.configureTestingModule({
      imports: [AdminComponent],
      providers: [{ provide: AdminApiService, useValue: api }],
    }).compileComponents();
  });

  function button(root: HTMLElement, label: string): HTMLButtonElement {
    const found = Array.from(root.querySelectorAll('button')).find(
      (b) => b.textContent?.trim() === label,
    );
    if (!found) {
      throw new Error(`button "${label}" not found`);
    }
    return found;
  }

  it('loads wallets and audit logs on start', () => {
    const fixture = TestBed.createComponent(AdminComponent);
    fixture.detectChanges();

    expect(api.listWallets).toHaveBeenCalledWith({ email: '', status: '', page: 0, size: 10 });
    expect(api.listAuditLogs).toHaveBeenCalledWith({ action: '', page: 0, size: 10 });
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('alice@example.com');
  });

  it('requires a reason, then freezes the wallet and refreshes the audit log', async () => {
    const fixture = TestBed.createComponent(AdminComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;

    button(root, 'Freeze').click();
    fixture.detectChanges();
    // NgForm registers ngModel controls in a microtask; wait before typing into the field.
    await fixture.whenStable();
    expect(button(root, 'Confirm').disabled).toBe(true);

    const input = root.querySelector<HTMLInputElement>('#status-reason');
    if (!input) {
      throw new Error('reason input not found');
    }
    input.value = 'Fraud review';
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    await fixture.whenStable();
    // ngModel writes the value asynchronously; render again so [disabled] sees the new reason.
    fixture.detectChanges();
    expect(button(root, 'Confirm').disabled).toBe(false);

    button(root, 'Confirm').click();
    fixture.detectChanges();

    expect(api.changeWalletStatus).toHaveBeenCalledWith('w-1', 'FROZEN', 'Fraud review');
    expect(api.listAuditLogs).toHaveBeenCalledTimes(2);
    expect(root.textContent).toContain('FROZEN');
    expect(button(root, 'Unfreeze')).toBeTruthy();
  });

  it('sets a custom daily limit with a reason', async () => {
    const fixture = TestBed.createComponent(AdminComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;
    expect(root.textContent).toContain('Default');

    button(root, 'Limit').click();
    fixture.detectChanges();
    await fixture.whenStable();

    for (const [id, value] of [
      ['#limit-amount', '2000'],
      ['#limit-reason', 'KYC tier 1'],
    ]) {
      const input = root.querySelector<HTMLInputElement>(id)!;
      input.value = value;
      input.dispatchEvent(new Event('input'));
    }
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    button(root, 'Save limit').click();
    fixture.detectChanges();

    expect(api.changeDailyLimit).toHaveBeenCalledWith('w-1', 2000, 'KYC tier 1');
    expect(root.textContent).toContain('2,000.00');
  });

  it('runs the ledger reconciliation and shows mismatches', () => {
    const fixture = TestBed.createComponent(AdminComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;

    button(root, 'Run check').click();
    fixture.detectChanges();

    expect(api.runReconciliation).toHaveBeenCalled();
    expect(root.textContent).toContain('1 of 3 wallets are out of balance');
    expect(root.textContent).toContain('w-9');
    const invariants = root.querySelector('[data-testid="recon-invariants"]')!.textContent!;
    expect(invariants).toContain('TRANSFER_PAIRS: OK');
    expect(invariants).toContain('SYSTEM_TOTAL: 1');
    expect(root.textContent).toContain('Total balance 250.00 THB');
  });

  it('reverses a completed transfer from the audit log with a reason', async () => {
    api.listAuditLogs.mockReturnValue(
      of({
        items: [
          {
            id: 'log-1',
            actorUserId: 'u-1',
            actorEmail: 'alice@example.com',
            action: 'TRANSFER_COMPLETED',
            entityType: 'TRANSFER',
            entityId: 't-1',
            requestId: 'req',
            metadata: {},
            createdAt: '2026-12-18T00:00:00Z',
          },
        ],
        page: 0,
        size: 10,
        totalElements: 1,
        totalPages: 1,
      }),
    );
    const fixture = TestBed.createComponent(AdminComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;

    button(root, 'Reverse transfer').click();
    fixture.detectChanges();
    await fixture.whenStable();
    const input = root.querySelector<HTMLInputElement>('#reversal-reason')!;
    input.value = 'Fraud';
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();

    button(root, 'Confirm reversal').click();
    fixture.detectChanges();

    expect(api.reverseTransfer).toHaveBeenCalledWith(
      't-1',
      'Fraud',
      expect.stringMatching(/^rev-/),
    );
  });

  it('reverses a transfer from the transactions table when the audit page does not list it', async () => {
    const transaction = {
      entryId: 'e-1',
      referenceId: 't-1',
      userEmail: 'alice@example.com',
      counterpartyEmail: 'bob@example.com',
      entryType: 'TRANSFER_OUT',
      direction: 'DEBIT',
      amount: 200,
      note: null,
      transferStatus: 'COMPLETED',
      createdAt: '2026-12-18T00:00:00Z',
    };
    const page = { page: 0, size: 10, totalElements: 1, totalPages: 1 };
    api.listTransactions.mockReturnValue(of({ items: [transaction], ...page }));
    const fixture = TestBed.createComponent(AdminComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;

    button(root, 'Reverse').click();
    fixture.detectChanges();
    await fixture.whenStable();
    const inputs = root.querySelectorAll<HTMLInputElement>('#reversal-reason');
    expect(inputs.length).toBe(1);
    inputs[0].value = 'Fraud';
    inputs[0].dispatchEvent(new Event('input'));
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    api.listTransactions.mockReturnValue(
      of({ items: [{ ...transaction, transferStatus: 'REVERSED' }], ...page }),
    );

    button(root, 'Confirm reversal').click();
    fixture.detectChanges();

    expect(api.reverseTransfer).toHaveBeenCalledWith(
      't-1',
      'Fraud',
      expect.stringMatching(/^rev-/),
    );
    expect(root.querySelector('#reversal-reason')).toBeNull();
    expect(root.textContent).toContain('REVERSED');
    expect(() => button(root, 'Reverse')).toThrow();
  });

  it('filters the audit log by an action from its first page', () => {
    const fixture = TestBed.createComponent(AdminComponent);
    fixture.detectChanges();
    const select = (fixture.nativeElement as HTMLElement).querySelector<HTMLSelectElement>(
      '#audit-action',
    )!;

    select.value = Array.from(select.options).find(
      (o) => o.textContent === 'CARD_TOPUP_FAILED',
    )!.value;
    select.dispatchEvent(new Event('change'));

    expect(api.listAuditLogs).toHaveBeenLastCalledWith({
      action: 'CARD_TOPUP_FAILED',
      page: 0,
      size: 10,
    });
  });

  describe('what each action refreshes', () => {
    /** Every list has three pages and answers with the page that was asked for. */
    function givenLists(): void {
      const page = (items: unknown[], n = 0) =>
        of({ items, page: n, size: 10, totalElements: 30, totalPages: 3 });
      api.listWallets.mockImplementation((q) => page([wallet], q.page));
      api.listTransactions.mockImplementation((q) => page([transfer], q.page));
      api.listRiskAlerts.mockImplementation((q) => page([alert], q.page));
      api.listWebhooks.mockImplementation((n) => page([webhook], n));
      api.listAuditLogs.mockImplementation((q) => page([transferLog], q.page));
    }

    /** Opens page 2 of every list, then forgets the calls made so far. */
    function open(): ComponentFixture<AdminComponent> {
      givenLists();
      const fixture = TestBed.createComponent(AdminComponent);
      fixture.detectChanges();
      Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('button'))
        .filter((b) => b.textContent?.trim() === 'Next')
        .forEach((b) => b.click());
      fixture.detectChanges();
      vi.clearAllMocks();
      return fixture;
    }

    function pagesAsked(list: ReturnType<typeof vi.fn>): unknown[] {
      return list.mock.calls.map(([q]) => (typeof q === 'number' ? q : q.page));
    }

    function reloaded() {
      return {
        wallets: pagesAsked(api.listWallets),
        transactions: pagesAsked(api.listTransactions),
        alerts: pagesAsked(api.listRiskAlerts),
        webhooks: pagesAsked(api.listWebhooks),
        audit: pagesAsked(api.listAuditLogs),
      };
    }

    const nothing = { wallets: [], transactions: [], alerts: [], webhooks: [], audit: [] };

    async function type(
      fixture: ComponentFixture<AdminComponent>,
      id: string,
      value: string,
    ): Promise<void> {
      fixture.detectChanges();
      await fixture.whenStable();
      const input = (fixture.nativeElement as HTMLElement).querySelector<HTMLInputElement>(id)!;
      input.value = value;
      input.dispatchEvent(new Event('input'));
      fixture.detectChanges();
      await fixture.whenStable();
      fixture.detectChanges();
    }

    it('dismissing an alert reloads the alerts and the audit log', () => {
      const fixture = open();

      button(fixture.nativeElement, 'Dismiss').click();

      expect(api.dismissRiskAlert).toHaveBeenCalledWith('a-1');
      expect(reloaded()).toEqual({ ...nothing, alerts: [1], audit: [0] });
    });

    it('freezing from an alert also reloads the wallets', () => {
      const fixture = open();

      button(fixture.nativeElement, 'Freeze wallet').click();

      expect(api.freezeFromRiskAlert).toHaveBeenCalledWith('a-1');
      expect(reloaded()).toEqual({ ...nothing, alerts: [1], wallets: [1], audit: [0] });
    });

    it('replaying a webhook updates its row without a reload', () => {
      const fixture = open();
      const answer = new Subject<unknown>();
      api.retryWebhook.mockReturnValue(answer);
      const root = fixture.nativeElement as HTMLElement;

      button(root, 'Retry').click();
      fixture.detectChanges();
      expect(button(root, 'Replaying…').disabled).toBe(true);
      answer.next({ ...webhook, attemptCount: 7 });
      fixture.detectChanges();

      expect(api.retryWebhook).toHaveBeenCalledWith('wh-1');
      expect(button(root, 'Retry').closest('tr')!.textContent).toContain('7');
      expect(reloaded()).toEqual(nothing);
    });

    it('freezing a wallet reloads only the audit log', async () => {
      const fixture = open();

      button(fixture.nativeElement, 'Freeze').click();
      await type(fixture, '#status-reason', 'Fraud review');
      button(fixture.nativeElement, 'Confirm').click();

      expect(reloaded()).toEqual({ ...nothing, audit: [0] });
    });

    it('a reversal reloads transactions, wallets and the audit log', async () => {
      const fixture = open();

      button(fixture.nativeElement, 'Reverse transfer').click();
      await type(fixture, '#reversal-reason', 'Fraud');
      button(fixture.nativeElement, 'Confirm reversal').click();

      expect(reloaded()).toEqual({ ...nothing, transactions: [1], wallets: [1], audit: [0] });
    });

    it('a failed reversal keeps the form, and the retry sends the same key', async () => {
      const fixture = open();
      const root = fixture.nativeElement as HTMLElement;
      api.reverseTransfer.mockReturnValueOnce(throwError(() => new Error('timeout')));

      button(root, 'Reverse').click();
      await type(fixture, '#reversal-reason', 'Fraud');
      button(root, 'Confirm reversal').click();
      fixture.detectChanges();
      expect(root.textContent).toContain('Could not reverse the transfer.');
      expect(reloaded()).toEqual(nothing);
      button(root, 'Confirm reversal').click();
      fixture.detectChanges();

      const keys = api.reverseTransfer.mock.calls.map((call) => call[2]);
      expect(keys).toHaveLength(2);
      expect(keys[1]).toBe(keys[0]);
      expect(root.querySelector('#reversal-reason')).toBeNull();
    });

    it('only one reversal form is open when both lists show the transfer', async () => {
      const fixture = open();
      const root = fixture.nativeElement as HTMLElement;

      button(root, 'Reverse').click();
      await type(fixture, '#reversal-reason', 'Fraud');
      button(root, 'Reverse transfer').click();
      fixture.detectChanges();
      await fixture.whenStable();

      const inputs = root.querySelectorAll<HTMLInputElement>('#reversal-reason');
      expect(inputs).toHaveLength(1);
      expect(inputs[0].value).toBe('');
      expect(inputs[0].closest('app-admin-audit-log')).not.toBeNull();
    });
  });
});

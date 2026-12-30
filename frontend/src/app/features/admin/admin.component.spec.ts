import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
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
});

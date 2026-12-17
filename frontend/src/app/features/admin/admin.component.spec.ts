import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { AdminWallet, Page } from '../../core/models/wallet.models';
import { AdminApiService } from '../../core/services/admin-api.service';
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
    changeWalletStatus: ReturnType<typeof vi.fn>;
  };

  beforeEach(async () => {
    api = {
      listWallets: vi.fn(() => of(walletPage)),
      listAuditLogs: vi.fn(() =>
        of({ items: [], page: 0, size: 10, totalElements: 0, totalPages: 0 }),
      ),
      changeWalletStatus: vi.fn(() =>
        of({ walletId: 'w-1', status: 'FROZEN', updatedAt: '2026-12-18T01:00:00Z' }),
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
});

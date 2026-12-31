import { ChangeDetectionStrategy, Component, OnInit, inject, output, signal } from '@angular/core';
import { problemOf } from '../../core/errors/http-error';
import { ToastService } from '../../core/errors/toast.service';
import { AdminWalletEntity } from '../../domain/entities/admin/admin.entity';
import { WalletStatus } from '../../domain/entities/wallet/wallet.entity';
import { AdminFacade } from './data-access/admin.facade';
import { PagedList } from './data-access/paged-list';
import { parseDailyLimit, toggledWalletStatus } from './domain/admin-rules';
import { AdminWalletsComponent, PendingStatusChange } from './ui/admin-wallets.component';

/** Admin: customer wallets, with freeze / unfreeze and the daily transfer limit. */
@Component({
  selector: 'app-wallets-section',
  imports: [AdminWalletsComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-admin-wallets
      [wallets]="list.items()"
      [loading]="list.loading()"
      [total]="list.total()"
      [page]="list.page()"
      [pages]="list.pages()"
      [pending]="pending()"
      [pendingLimit]="pendingLimit()"
      [saving]="saving()"
      [actionError]="actionError()"
      [(emailQuery)]="emailQuery"
      [(statusFilter)]="statusFilter"
      [(reason)]="reason"
      [(limitAmount)]="limitAmount"
      [(limitReason)]="limitReason"
      (pageRequested)="list.load($event)"
      (startStatusChange)="startStatusChange($event)"
      (confirmStatusChange)="confirmStatusChange()"
      (cancelStatusChange)="cancelStatusChange()"
      (startLimitChange)="startLimitChange($event)"
      (confirmLimitChange)="confirmLimitChange()"
      (cancelLimitChange)="pendingLimit.set(null)"
    />
  `,
})
export class WalletsSectionComponent implements OnInit {
  private readonly data = inject(AdminFacade);
  private readonly toasts = inject(ToastService);

  protected readonly emailQuery = signal('');
  protected readonly statusFilter = signal<WalletStatus | ''>('');
  protected readonly list = new PagedList<AdminWalletEntity>(
    (page, size) =>
      this.data.listWallets({
        email: this.emailQuery(),
        status: this.statusFilter(),
        page,
        size,
      }),
    (err) => this.toasts.reportUnlessGlobal(err, 'Could not load wallets.'),
  );

  protected readonly pending = signal<PendingStatusChange | null>(null);
  protected readonly reason = signal('');
  protected readonly pendingLimit = signal<AdminWalletEntity | null>(null);
  protected readonly limitAmount = signal<number | string | null>(null);
  protected readonly limitReason = signal('');
  protected readonly saving = signal(false);
  protected readonly actionError = signal<string | null>(null);

  /** A wallet's status or limit was changed. */
  readonly changed = output<void>();

  ngOnInit(): void {
    this.list.load(0);
  }

  reload(): void {
    this.list.reload();
  }

  protected startStatusChange(wallet: AdminWalletEntity): void {
    this.pendingLimit.set(null);
    this.pending.set({ wallet, target: toggledWalletStatus(wallet.status) });
    this.reason.set('');
    this.actionError.set(null);
  }

  protected cancelStatusChange(): void {
    this.pending.set(null);
  }

  protected confirmStatusChange(): void {
    const change = this.pending();
    if (!change || !this.reason().trim()) {
      return;
    }
    this.saving.set(true);
    this.data.changeWalletStatus(change.wallet.walletId, change.target, this.reason()).subscribe({
      next: (res) => {
        this.list.updateItems((w) =>
          w.walletId === res.walletId ? { ...w, status: res.status } : w,
        );
        this.pending.set(null);
        this.saving.set(false);
        this.changed.emit();
      },
      error: (err: unknown) => {
        const problem = problemOf(err);
        this.actionError.set(problem?.detail ?? 'Could not change the wallet status.');
        this.saving.set(false);
      },
    });
  }

  protected startLimitChange(wallet: AdminWalletEntity): void {
    this.pending.set(null);
    this.pendingLimit.set(wallet);
    this.limitAmount.set(wallet.dailyTransferLimit);
    this.limitReason.set('');
    this.actionError.set(null);
  }

  protected confirmLimitChange(): void {
    const wallet = this.pendingLimit();
    if (!wallet || !this.limitReason().trim()) {
      return;
    }
    const parsed = parseDailyLimit(this.limitAmount());
    if (!parsed.ok) {
      this.actionError.set(parsed.error);
      return;
    }
    this.saving.set(true);
    this.data.changeDailyLimit(wallet.walletId, parsed.limit, this.limitReason()).subscribe({
      next: (res) => {
        const stored = res.customLimit ? res.dailyLimit : null;
        this.list.updateItems((w) =>
          w.walletId === wallet.walletId ? { ...w, dailyTransferLimit: stored } : w,
        );
        this.pendingLimit.set(null);
        this.saving.set(false);
        this.changed.emit();
      },
      error: (err: unknown) => {
        const problem = problemOf(err);
        this.actionError.set(problem?.detail ?? 'Could not change the daily limit.');
        this.saving.set(false);
      },
    });
  }
}

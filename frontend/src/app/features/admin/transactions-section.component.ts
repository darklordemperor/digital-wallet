import { ChangeDetectionStrategy, Component, OnInit, inject, output, signal } from '@angular/core';
import { ToastService } from '../../core/errors/toast.service';
import { AdminTransactionEntity } from '../../domain/entities/admin/admin.entity';
import { AdminFacade } from './data-access/admin.facade';
import { PagedList } from './data-access/paged-list';
import { ReversalState } from './data-access/reversal-state';
import { AdminTransactionsComponent } from './ui/admin-transactions.component';

/** Admin: transactions of all users. A completed transfer can be reversed here. */
@Component({
  selector: 'app-transactions-section',
  imports: [AdminTransactionsComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-admin-transactions
      [transactions]="list.items()"
      [loading]="list.loading()"
      [total]="list.total()"
      [page]="list.page()"
      [pages]="list.pages()"
      [(emailQuery)]="emailQuery"
      [(typeFilter)]="typeFilter"
      (pageRequested)="list.load($event)"
      [saving]="reversal.saving()"
      [reversalTarget]="reversal.targetIn('transactions')"
      [reversalError]="reversal.error()"
      [(reversalReason)]="reversal.reason"
      (reversalRequested)="reversal.start($event, 'transactions')"
      (confirmReversal)="confirmReversal()"
      (cancelReversal)="reversal.cancel()"
    />
  `,
})
export class TransactionsSectionComponent implements OnInit {
  private readonly data = inject(AdminFacade);
  private readonly toasts = inject(ToastService);
  protected readonly reversal = inject(ReversalState);

  protected readonly emailQuery = signal('');
  protected readonly typeFilter = signal('');
  protected readonly list = new PagedList<AdminTransactionEntity>(
    (page, size) =>
      this.data.listTransactions({
        email: this.emailQuery(),
        type: this.typeFilter(),
        page,
        size,
      }),
    (err) => this.toasts.reportUnlessGlobal(err, 'Could not load transactions.'),
  );

  readonly reversed = output<void>();

  ngOnInit(): void {
    this.list.load(0);
  }

  reload(): void {
    this.list.reload();
  }

  protected confirmReversal(): void {
    this.reversal.confirm(() => this.reversed.emit());
  }
}

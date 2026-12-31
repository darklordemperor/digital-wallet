import { ChangeDetectionStrategy, Component, OnInit, inject, output, signal } from '@angular/core';
import { ToastService } from '../../core/errors/toast.service';
import { AuditLogEntity } from '../../domain/entities/admin/admin.entity';
import { AdminFacade } from './data-access/admin.facade';
import { PagedList } from './data-access/paged-list';
import { ReversalState } from './data-access/reversal-state';
import { AdminAuditLogComponent } from './ui/admin-audit-log.component';

/** Admin: the audit trail. A completed transfer can be reversed here. */
@Component({
  selector: 'app-audit-log-section',
  imports: [AdminAuditLogComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-admin-audit-log
      [logs]="list.items()"
      [actions]="actions"
      [loading]="list.loading()"
      [total]="list.total()"
      [page]="list.page()"
      [pages]="list.pages()"
      [saving]="reversal.saving()"
      [reversalTarget]="reversal.targetIn('audit-log')"
      [reversalError]="reversal.error()"
      [(actionFilter)]="actionFilter"
      [(reversalReason)]="reversal.reason"
      (pageRequested)="list.load($event)"
      (startReversal)="reversal.start($event, 'audit-log')"
      (confirmReversal)="confirmReversal()"
      (cancelReversal)="reversal.cancel()"
    />
  `,
})
export class AuditLogSectionComponent implements OnInit {
  private readonly data = inject(AdminFacade);
  private readonly toasts = inject(ToastService);
  protected readonly reversal = inject(ReversalState);

  protected readonly actions: readonly string[] = [
    'WALLET_FROZEN',
    'WALLET_UNFROZEN',
    'TRANSFER_COMPLETED',
    'TOPUP_COMPLETED',
    'USER_REGISTERED',
    'USER_LOGGED_OUT',
    'REFRESH_TOKEN_REUSE_DETECTED',
    'WALLET_DAILY_LIMIT_CHANGED',
    'LOGIN_FAILED',
    'ACCOUNT_LOCKED',
    'PASSWORD_CHANGED',
    'TRANSFER_REVERSED',
    'PAYMENT_ALIAS_LINKED',
  ];

  protected readonly actionFilter = signal('');
  protected readonly list = new PagedList<AuditLogEntity>(
    (page, size) => this.data.listAuditLogs({ action: this.actionFilter(), page, size }),
    (err) => this.toasts.reportUnlessGlobal(err, 'Could not load the audit log.'),
  );

  readonly reversed = output<void>();

  ngOnInit(): void {
    this.list.load(0);
  }

  /** New entries are on the first page. */
  showLatest(): void {
    this.list.load(0);
  }

  protected confirmReversal(): void {
    this.reversal.confirm(() => this.reversed.emit());
  }
}

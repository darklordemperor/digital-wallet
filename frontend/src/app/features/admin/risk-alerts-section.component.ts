import { ChangeDetectionStrategy, Component, OnInit, inject, output, signal } from '@angular/core';
import { Observable } from 'rxjs';
import { ToastService } from '../../core/errors/toast.service';
import { RiskAlertEntity } from '../../domain/entities/admin/admin.entity';
import { AdminFacade } from './data-access/admin.facade';
import { PagedList } from './data-access/paged-list';
import { AdminRiskAlertsComponent } from './ui/admin-risk-alerts.component';

/** Admin: risk alerts, closed by dismissing them or by freezing the wallet. */
@Component({
  selector: 'app-risk-alerts-section',
  imports: [AdminRiskAlertsComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-admin-risk-alerts
      [alerts]="list.items()"
      [loading]="list.loading()"
      [total]="list.total()"
      [page]="list.page()"
      [pages]="list.pages()"
      [saving]="saving()"
      [(statusFilter)]="statusFilter"
      (pageRequested)="list.load($event)"
      (freezeWallet)="freezeWallet($event)"
      (dismissAlert)="dismiss($event)"
    />
  `,
})
export class RiskAlertsSectionComponent implements OnInit {
  private readonly data = inject(AdminFacade);
  private readonly toasts = inject(ToastService);

  protected readonly statusFilter = signal('OPEN');
  protected readonly list = new PagedList<RiskAlertEntity>(
    (page, size) => this.data.listRiskAlerts({ status: this.statusFilter(), page, size }),
    (err) => this.toasts.reportUnlessGlobal(err, 'Could not load risk alerts.'),
  );
  protected readonly saving = signal(false);

  readonly dismissed = output<void>();
  readonly walletFrozen = output<void>();

  ngOnInit(): void {
    this.list.load(0);
  }

  protected dismiss(alertId: string): void {
    this.close(this.data.dismissRiskAlert(alertId), () => this.dismissed.emit());
  }

  protected freezeWallet(alertId: string): void {
    this.close(this.data.freezeFromRiskAlert(alertId), () => this.walletFrozen.emit());
  }

  private close(request: Observable<RiskAlertEntity>, onClosed: () => void): void {
    this.saving.set(true);
    request.subscribe({
      next: () => {
        this.saving.set(false);
        this.list.reload();
        onClosed();
      },
      error: (err: unknown) => {
        this.saving.set(false);
        this.toasts.reportUnlessGlobal(err, 'Could not update the risk alert.');
      },
    });
  }
}

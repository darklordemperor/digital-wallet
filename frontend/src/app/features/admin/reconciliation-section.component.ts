import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { ToastService } from '../../core/errors/toast.service';
import { ReconciliationReportEntity } from '../../domain/entities/admin/admin.entity';
import { AdminFacade } from './data-access/admin.facade';
import { AdminReconciliationComponent } from './ui/admin-reconciliation.component';

/** Admin: compares the wallet balances with the ledger on request. */
@Component({
  selector: 'app-reconciliation-section',
  imports: [AdminReconciliationComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-admin-reconciliation [report]="report()" [running]="running()" (run)="run()" />
  `,
})
export class ReconciliationSectionComponent {
  private readonly data = inject(AdminFacade);
  private readonly toasts = inject(ToastService);

  protected readonly report = signal<ReconciliationReportEntity | null>(null);
  protected readonly running = signal(false);

  protected run(): void {
    this.running.set(true);
    this.data.runReconciliation().subscribe({
      next: (report) => {
        this.report.set(report);
        this.running.set(false);
      },
      error: (err: unknown) => {
        this.running.set(false);
        this.toasts.reportUnlessGlobal(err, 'Could not run the reconciliation check.');
      },
    });
  }
}

import { ChangeDetectionStrategy, Component } from '@angular/core';
import { AuditLogSectionComponent } from './audit-log-section.component';
import { ReversalState } from './data-access/reversal-state';
import { ReconciliationSectionComponent } from './reconciliation-section.component';
import { RiskAlertsSectionComponent } from './risk-alerts-section.component';
import { StatementJobsComponent } from './statement-jobs.component';
import { TransactionsSectionComponent } from './transactions-section.component';
import { WalletsSectionComponent } from './wallets-section.component';
import { WebhooksSectionComponent } from './webhooks-section.component';

/** The back office page. Each section keeps its own state; this page says what an action refreshes. */
@Component({
  selector: 'app-admin',
  imports: [
    ReconciliationSectionComponent,
    WalletsSectionComponent,
    TransactionsSectionComponent,
    RiskAlertsSectionComponent,
    WebhooksSectionComponent,
    AuditLogSectionComponent,
    StatementJobsComponent,
  ],
  providers: [ReversalState],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="space-y-8">
      <div>
        <h1 class="text-2xl font-bold text-slate-900" i18n="@@admin.admin-console">
          Admin Console
        </h1>
        <p
          class="text-sm text-slate-600"
          i18n="@@admin.monitor-customer-wallets-inspect-all-transaction"
        >
          Monitor customer wallets, inspect all transaction flows, and review the audit trail.
        </p>
      </div>

      <app-reconciliation-section class="block" />
      <app-wallets-section class="block" #wallets (changed)="audit.showLatest()" />
      <app-transactions-section
        class="block"
        #transactions
        (reversed)="transactions.reload(); wallets.reload(); audit.showLatest()"
      />
      <app-risk-alerts-section
        class="block"
        (dismissed)="audit.showLatest()"
        (walletFrozen)="wallets.reload(); audit.showLatest()"
      />
      <app-webhooks-section class="block" />
      <app-audit-log-section
        class="block"
        #audit
        (reversed)="transactions.reload(); wallets.reload(); audit.showLatest()"
      />
      <app-statement-jobs class="block" />
    </div>
  `,
})
export class AdminComponent {}

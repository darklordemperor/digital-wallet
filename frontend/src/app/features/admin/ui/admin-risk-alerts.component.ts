import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, input, model, output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RiskAlertEntity } from '../../../domain/entities/admin/admin.entity';
import { AdminPagerComponent } from './admin-pager.component';
import { SkeletonComponent } from '../../../shared/ui/skeleton.component';

/** Risk & fraud alert queue: freeze the wallet or dismiss the alert. */
@Component({
  selector: 'app-admin-risk-alerts',
  imports: [FormsModule, DatePipe, AdminPagerComponent, SkeletonComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section
      class="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden"
      aria-labelledby="risk-alerts-heading"
    >
      <div
        class="p-4 sm:p-5 border-b border-slate-200 flex flex-wrap items-center justify-between gap-3"
      >
        <div>
          <h2
            id="risk-alerts-heading"
            class="text-lg font-semibold text-slate-900"
            i18n="@@admin.risk-fraud-alerts"
          >
            Risk &amp; Fraud Alerts
          </h2>
          <p class="text-xs text-slate-500" i18n="@@admin.high-amount-80-daily-limit-and">
            High-amount (&ge;80% daily limit) and velocity burst (&ge;3 transfers / 60s) detections.
          </p>
        </div>
        <div class="flex items-center gap-2">
          <label for="risk-status" class="sr-only" i18n="@@admin.filter-alerts-by-status"
            >Filter alerts by status</label
          >
          <select
            id="risk-status"
            [ngModel]="statusFilter()"
            (ngModelChange)="statusFilter.set($event); pageRequested.emit(0)"
            class="rounded-xl border border-slate-300 px-3 py-1.5 text-sm bg-white"
          >
            <option value="OPEN" i18n="@@admin.open-only">Open only</option>
            <option value="" i18n="@@admin.all-alerts">All alerts</option>
            <option value="ACTIONED" i18n="@@admin.actioned">Actioned</option>
            <option value="DISMISSED" i18n="@@admin.dismissed">Dismissed</option>
          </select>
          <button
            type="button"
            (click)="pageRequested.emit(page())"
            class="rounded-xl border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 cursor-pointer"
            i18n="@@admin.refresh"
          >
            Refresh
          </button>
        </div>
      </div>

      @if (loading()) {
        <app-skeleton variant="list" [rows]="3" [padded]="true">
          <ng-container i18n="@@admin.loading-risk-alerts">Loading risk alerts…</ng-container>
        </app-skeleton>
      } @else if (alerts().length === 0) {
        <p class="p-6 text-sm text-slate-500" i18n="@@admin.no-risk-alerts-match-this-filter">
          No risk alerts match this filter.
        </p>
      } @else {
        <ul class="divide-y divide-slate-100">
          @for (alert of alerts(); track alert.id) {
            <li class="px-4 py-3.5 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
              <div class="space-y-1">
                <div class="flex flex-wrap items-center gap-2">
                  <span
                    [class]="
                      alert.severity === 'HIGH'
                        ? 'bg-rose-50 text-rose-700 border-rose-200'
                        : 'bg-amber-50 text-amber-800 border-amber-200'
                    "
                    class="inline-block rounded-full border px-2 py-0.5 text-xs font-semibold"
                  >
                    {{ alert.severity }} · {{ alert.ruleCode }}
                  </span>
                  <span
                    [class]="
                      alert.status === 'OPEN'
                        ? 'bg-sky-50 text-sky-700 border-sky-200'
                        : 'bg-slate-50 text-slate-600 border-slate-200'
                    "
                    class="inline-block rounded-full border px-2 py-0.5 text-xs font-medium"
                  >
                    {{ alert.status }}
                  </span>
                  <span class="text-xs text-slate-500">{{ alert.createdAt | date: 'short' }}</span>
                </div>
                <p class="text-sm font-medium text-slate-900">{{ alert.userEmail }}</p>
                <p class="text-xs text-slate-600">{{ alert.summary }}</p>
              </div>
              @if (alert.status === 'OPEN') {
                <div class="flex items-center gap-2 shrink-0">
                  <button
                    type="button"
                    (click)="freezeWallet.emit(alert.id)"
                    [disabled]="saving()"
                    class="rounded-lg bg-rose-600 text-white px-3 py-1.5 text-xs font-semibold hover:bg-rose-700 cursor-pointer disabled:opacity-40"
                    i18n="@@admin.freeze-wallet"
                  >
                    Freeze wallet
                  </button>
                  <button
                    type="button"
                    (click)="dismissAlert.emit(alert.id)"
                    [disabled]="saving()"
                    class="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 cursor-pointer disabled:opacity-40"
                    i18n="@@admin.dismiss"
                  >
                    Dismiss
                  </button>
                </div>
              }
            </li>
          }
        </ul>
      }
      <app-admin-pager
        [total]="total()"
        label="alerts"
        [page]="page()"
        [pages]="pages()"
        (pageRequested)="pageRequested.emit($event)"
      />
    </section>
  `,
})
export class AdminRiskAlertsComponent {
  readonly alerts = input.required<readonly RiskAlertEntity[]>();
  readonly loading = input(false);
  readonly total = input(0);
  readonly page = input(0);
  readonly pages = input(0);
  readonly saving = input(false);

  readonly statusFilter = model('OPEN');

  readonly pageRequested = output<number>();
  readonly freezeWallet = output<string>();
  readonly dismissAlert = output<string>();
}

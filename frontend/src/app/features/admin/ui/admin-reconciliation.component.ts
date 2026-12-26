import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { ReconciliationReportEntity } from '../../../domain/entities/admin/admin.entity';
import { ThbCurrencyPipe } from '../../../shared/money/thb-currency.pipe';

/** Ledger reconciliation result and the "Run check" button. */
@Component({
  selector: 'app-admin-reconciliation',
  imports: [DatePipe, ThbCurrencyPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section
      class="bg-white rounded-2xl border border-slate-200 shadow-sm p-4 sm:p-5 flex flex-wrap items-center gap-4 justify-between"
      aria-labelledby="recon-title"
    >
      <div>
        <h2
          id="recon-title"
          class="text-base font-semibold text-slate-900"
          i18n="@@admin.ledger-reconciliation"
        >
          Ledger reconciliation
        </h2>
        @if (report(); as r) {
          @if (r.mismatchCount === 0) {
            <p class="text-sm text-emerald-700" data-testid="recon-result">
              All {{ r.walletsChecked }} wallets match their ledger ({{
                r.checkedAt | date: 'medium'
              }}).
            </p>
          } @else {
            <p class="text-sm text-rose-700" data-testid="recon-result">
              {{ r.mismatchCount }} of {{ r.walletsChecked }} wallets are out of balance.
            </p>
            <ul class="mt-1 text-xs text-rose-700 font-mono">
              @for (m of r.mismatches.slice(0, 5); track m.walletId) {
                <li>
                  {{ m.walletId }}: wallet {{ m.walletBalance | thbCurrency: 'none' }} vs ledger
                  {{ m.ledgerBalance | thbCurrency: 'none' }}
                </li>
              }
            </ul>
          }
          @if (r.invariants?.length) {
            <ul class="mt-2 flex flex-wrap gap-2" data-testid="recon-invariants">
              @for (check of r.invariants; track check.name) {
                <li
                  class="rounded-full px-2.5 py-0.5 text-xs font-medium"
                  [class]="
                    check.violations === 0
                      ? 'bg-emerald-50 text-emerald-700'
                      : 'bg-rose-50 text-rose-700'
                  "
                  [title]="check.description"
                >
                  {{ check.name }}: {{ check.violations === 0 ? 'OK' : check.violations }}
                </li>
              }
            </ul>
            @if (r.totalWalletBalance !== undefined && r.totalTopups !== undefined) {
              <p class="mt-1 text-xs text-slate-500 font-money">
                Total balance {{ r.totalWalletBalance | thbCurrency }} · total top-ups
                {{ r.totalTopups | thbCurrency }}
                @if (r.totalSentOut) {
                  · sent to other banks {{ r.totalSentOut | thbCurrency }}
                }
              </p>
            }
          }
        } @else {
          <p class="text-sm text-slate-600" i18n="@@admin.compares-every-wallet-balance-with-its">
            Compares every wallet balance with its ledger and checks system-wide double-entry
            invariants. Also runs every 15 minutes.
          </p>
        }
      </div>
      <button
        type="button"
        (click)="run.emit()"
        [disabled]="running()"
        class="rounded-xl border border-slate-300 bg-white py-2 px-4 text-sm font-medium text-slate-700 min-h-10 cursor-pointer disabled:opacity-40"
      >
        @if (running()) {
          <ng-container i18n="@@admin.checking">Checking…</ng-container>
        } @else {
          <ng-container i18n="@@admin.run-check">Run check</ng-container>
        }
      </button>
    </section>
  `,
})
export class AdminReconciliationComponent {
  readonly report = input<ReconciliationReportEntity | null>(null);
  readonly running = input(false);
  readonly run = output<void>();
}

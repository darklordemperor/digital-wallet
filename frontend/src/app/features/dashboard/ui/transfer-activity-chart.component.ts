import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { DailySummaryItemEntity } from '../../../domain/entities/wallet/wallet.entity';
import { ThbCurrencyPipe } from '../../../shared/money/thb-currency.pipe';

/** Bars of the money that came in and went out on each of the last days. */
@Component({
  selector: 'app-transfer-activity-chart',
  imports: [DatePipe, ThbCurrencyPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="bg-white rounded-2xl border border-slate-200 shadow-sm p-6">
      <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2 mb-5">
        <div>
          <h2
            class="text-base font-semibold text-slate-900"
            i18n="@@dashboard.7-day-transfer-activity"
          >
            7-Day Transfer Activity
          </h2>
          <p
            class="text-xs text-slate-500"
            i18n="@@dashboard.daily-incoming-and-outgoing-transfers-thb"
          >
            Daily incoming and outgoing transfers (THB).
          </p>
        </div>
        <div class="flex items-center gap-4 text-xs font-medium text-slate-600">
          <span class="inline-flex items-center gap-1.5">
            <span class="h-2.5 w-2.5 rounded-sm bg-emerald-500"></span>
            <ng-container i18n="@@dashboard.in">In:</ng-container>
            <span class="font-money font-semibold text-emerald-700">{{
              totalIn7d() | thbCurrency: 'none'
            }}</span>
          </span>
          <span class="inline-flex items-center gap-1.5">
            <span class="h-2.5 w-2.5 rounded-sm bg-blue-600"></span>
            <ng-container i18n="@@dashboard.out">Out:</ng-container>
            <span class="font-money font-semibold text-blue-700">{{
              totalOut7d() | thbCurrency: 'none'
            }}</span>
          </span>
        </div>
      </div>

      <div class="grid grid-cols-7 gap-2 sm:gap-4 items-end h-40 pt-4 border-b border-slate-100">
        @for (day of days(); track day.date) {
          <div class="flex flex-col items-center gap-1.5 h-full justify-end">
            <div class="flex items-end gap-1 h-28 w-full justify-center">
              <div
                class="w-3 sm:w-4 rounded-t-md bg-emerald-500/90 transition-all"
                [style.height.%]="barHeight(day.totalIn)"
                [title]="'In: ' + (day.totalIn | thbCurrency)"
              ></div>
              <div
                class="w-3 sm:w-4 rounded-t-md bg-blue-600/90 transition-all"
                [style.height.%]="barHeight(day.totalOut)"
                [title]="'Out: ' + (day.totalOut | thbCurrency)"
              ></div>
            </div>
            <span class="text-[10px] sm:text-xs text-slate-500 font-medium">
              {{ day.date | date: 'MMM d' }}
            </span>
          </div>
        }
      </div>
    </section>
  `,
})
export class TransferActivityChartComponent {
  readonly days = input.required<readonly DailySummaryItemEntity[]>();

  protected readonly totalIn7d = computed(() =>
    this.days().reduce((sum, item) => sum + item.totalIn, 0),
  );
  protected readonly totalOut7d = computed(() =>
    this.days().reduce((sum, item) => sum + item.totalOut, 0),
  );
  private readonly maxDailyAmount = computed(() => {
    const maxVal = this.days().reduce((max, item) => Math.max(max, item.totalIn, item.totalOut), 0);
    return maxVal > 0 ? maxVal : 1;
  });

  protected barHeight(amount: number): number {
    if (amount <= 0) {
      return 4;
    }
    return Math.max(10, Math.round((amount / this.maxDailyAmount()) * 100));
  }
}

import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { WebhookDeliveryEntity } from '../../../domain/entities/admin/admin.entity';
import { AdminPagerComponent } from './admin-pager.component';
import { SkeletonComponent } from '../../../shared/ui/skeleton.component';

/** Payment gateway webhook delivery log with replay. */
@Component({
  selector: 'app-admin-webhooks',
  imports: [DatePipe, AdminPagerComponent, SkeletonComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section
      class="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden"
      aria-labelledby="webhooks-heading"
    >
      <div
        class="p-4 sm:p-5 border-b border-slate-200 flex flex-wrap items-center justify-between gap-3"
      >
        <div>
          <h2
            id="webhooks-heading"
            class="text-lg font-semibold text-slate-900"
            i18n="@@admin.payment-webhook-deliveries"
          >
            Payment Webhook Deliveries
          </h2>
          <p class="text-xs text-slate-500" i18n="@@admin.signed-hmac-sha256-gateway-callbacks-for">
            Signed HMAC-SHA256 gateway callbacks for 3DS card top-ups with idempotent replay.
          </p>
        </div>
        <button
          type="button"
          (click)="pageRequested.emit(page())"
          class="rounded-xl border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 cursor-pointer"
          i18n="@@admin.refresh"
        >
          Refresh
        </button>
      </div>

      @if (loading()) {
        <app-skeleton variant="table" [rows]="4" [columns]="5">
          <ng-container i18n="@@admin.loading-webhook-deliveries">
            Loading webhook deliveries…
          </ng-container>
        </app-skeleton>
      } @else if (webhooks().length === 0) {
        <p class="p-6 text-sm text-slate-500" i18n="@@admin.no-webhook-deliveries-recorded-yet">
          No webhook deliveries recorded yet.
        </p>
      } @else {
        <div class="overflow-x-auto">
          <table class="w-full text-sm">
            <thead class="bg-slate-50 text-left text-xs uppercase tracking-wide text-slate-500">
              <tr>
                <th scope="col" class="px-4 py-3" i18n="@@admin.time">Time</th>
                <th scope="col" class="px-4 py-3" i18n="@@admin.event">Event</th>
                <th scope="col" class="px-4 py-3" i18n="@@admin.status">Status</th>
                <th scope="col" class="px-4 py-3 text-right" i18n="@@admin.attempts">Attempts</th>
                <th scope="col" class="px-4 py-3 text-right" i18n="@@admin.action">Action</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-slate-100">
              @for (wh of webhooks(); track wh.id) {
                <tr>
                  <td class="px-4 py-3 text-xs text-slate-500 whitespace-nowrap">
                    {{ wh.updatedAt | date: 'short' }}
                  </td>
                  <td class="px-4 py-3">
                    <p class="font-medium text-slate-900">{{ wh.eventType }}</p>
                    <p class="text-xs font-mono text-slate-500">{{ wh.eventId }}</p>
                    @if (wh.errorMessage) {
                      <p class="text-xs text-rose-600">{{ wh.errorMessage }}</p>
                    }
                  </td>
                  <td class="px-4 py-3 whitespace-nowrap">
                    <span
                      [class]="
                        wh.deliveryStatus === 'DELIVERED'
                          ? 'bg-emerald-50 text-emerald-700 border-emerald-200'
                          : 'bg-rose-50 text-rose-700 border-rose-200'
                      "
                      class="inline-block rounded-full border px-2.5 py-0.5 text-xs font-semibold"
                    >
                      {{ wh.deliveryStatus }} ({{ wh.httpStatus }})
                    </span>
                  </td>
                  <td class="px-4 py-3 text-right font-mono text-xs text-slate-700">
                    {{ wh.attemptCount }}
                  </td>
                  <td class="px-4 py-3 text-right whitespace-nowrap">
                    <button
                      type="button"
                      (click)="retry.emit(wh.id)"
                      [disabled]="retryingId() === wh.id"
                      class="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 cursor-pointer disabled:opacity-40"
                    >
                      @if (retryingId() === wh.id) {
                        <ng-container i18n="@@admin.replaying">Replaying…</ng-container>
                      } @else {
                        <ng-container i18n="@@admin.retry">Retry</ng-container>
                      }
                    </button>
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
      <app-admin-pager
        [total]="total()"
        label="deliveries"
        [page]="page()"
        [pages]="pages()"
        (pageRequested)="pageRequested.emit($event)"
      />
    </section>
  `,
})
export class AdminWebhooksComponent {
  readonly webhooks = input.required<readonly WebhookDeliveryEntity[]>();
  readonly loading = input(false);
  readonly total = input(0);
  readonly page = input(0);
  readonly pages = input(0);
  readonly retryingId = input<string | null>(null);

  readonly pageRequested = output<number>();
  readonly retry = output<string>();
}

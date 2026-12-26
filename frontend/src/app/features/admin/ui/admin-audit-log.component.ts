import { DatePipe, JsonPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, input, model, output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AuditLogEntity } from '../../../domain/entities/admin/admin.entity';
import { AdminPagerComponent } from './admin-pager.component';
import { SkeletonComponent } from '../../../shared/ui/skeleton.component';

/** Audit trail with action filter; completed transfers can be reversed from here. */
@Component({
  selector: 'app-admin-audit-log',
  imports: [FormsModule, DatePipe, JsonPipe, AdminPagerComponent, SkeletonComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section
      class="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden"
      aria-labelledby="audit-heading"
    >
      <div
        class="p-4 sm:p-5 border-b border-slate-200 flex flex-col sm:flex-row sm:items-center justify-between gap-3"
      >
        <h2
          id="audit-heading"
          class="text-lg font-semibold text-slate-900"
          i18n="@@admin.audit-log"
        >
          Audit Log
        </h2>
        <label for="audit-action" class="sr-only" i18n="@@admin.filter-by-action"
          >Filter by action</label
        >
        <select
          id="audit-action"
          [ngModel]="actionFilter()"
          (ngModelChange)="actionFilter.set($event); pageRequested.emit(0)"
          class="rounded-xl border border-slate-300 px-3 py-2 text-sm min-h-10 bg-white"
        >
          <option value="" i18n="@@admin.all-actions">All actions</option>
          @for (a of actions(); track a) {
            <option [value]="a">{{ a }}</option>
          }
        </select>
      </div>
      @if (loading()) {
        <app-skeleton variant="list" [rows]="4" [padded]="true">
          <ng-container i18n="@@admin.loading-audit-log">Loading audit log…</ng-container>
        </app-skeleton>
      } @else if (logs().length === 0) {
        <p class="p-6 text-sm text-slate-500" i18n="@@admin.no-audit-entries">No audit entries.</p>
      } @else {
        <ul class="divide-y divide-slate-100">
          @for (log of logs(); track log.id) {
            <li class="px-4 py-3 text-sm">
              <div class="flex flex-wrap items-baseline justify-between gap-2">
                <span class="font-semibold text-slate-900">{{ log.action }}</span>
                <time class="text-xs text-slate-500" [attr.datetime]="log.createdAt">{{
                  log.createdAt | date: 'medium'
                }}</time>
              </div>
              <p class="text-xs text-slate-600">
                by {{ log.actorEmail ?? 'system' }} · {{ log.entityType }}
                <span class="font-mono">{{ log.entityId }}</span>
              </p>
              @if (hasMetadata(log)) {
                <pre
                  class="mt-1 text-xs bg-slate-50 rounded-lg p-2 overflow-x-auto whitespace-pre-wrap break-all"
                  >{{ log.metadata | json }}</pre>
              }
              @if (log.action === 'TRANSFER_COMPLETED' && log.entityId) {
                @if (reversalTarget() === log.entityId) {
                  <form
                    class="mt-2 flex flex-wrap items-end gap-2"
                    (ngSubmit)="confirmReversal.emit()"
                    aria-label="Reverse transfer"
                    i18n-aria-label="@@admin.reverse-transfer"
                  >
                    <div class="flex-1 min-w-48">
                      <label
                        for="reversal-reason"
                        class="block text-xs font-medium text-slate-700"
                        i18n="@@admin.reason-required"
                        >Reason (required)</label
                      >
                      <input
                        id="reversal-reason"
                        name="reversalReason"
                        maxlength="255"
                        required
                        [ngModel]="reversalReason()"
                        (ngModelChange)="reversalReason.set($event)"
                        class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm min-h-10 bg-white"
                      />
                    </div>
                    <button
                      type="submit"
                      [disabled]="!reversalReason().trim() || saving()"
                      class="rounded-xl bg-rose-600 text-white py-2 px-4 text-sm font-semibold min-h-10 cursor-pointer disabled:opacity-40"
                    >
                      @if (saving()) {
                        <ng-container i18n="@@admin.reversing">Reversing…</ng-container>
                      } @else {
                        <ng-container i18n="@@admin.confirm-reversal"
                          >Confirm reversal</ng-container
                        >
                      }
                    </button>
                    <button
                      type="button"
                      (click)="cancelReversal.emit()"
                      class="rounded-xl border border-slate-300 bg-white py-2 px-4 text-sm font-medium text-slate-700 min-h-10 cursor-pointer"
                      i18n="@@admin.cancel"
                    >
                      Cancel
                    </button>
                    @if (reversalError(); as error) {
                      <p class="w-full text-sm text-rose-600" role="alert">{{ error }}</p>
                    }
                  </form>
                } @else {
                  <button
                    type="button"
                    (click)="startReversal.emit(log.entityId)"
                    class="mt-2 rounded-lg border border-rose-300 bg-white px-3 py-1.5 text-xs font-medium text-rose-700 hover:bg-rose-50 cursor-pointer"
                    i18n="@@admin.reverse-transfer"
                  >
                    Reverse transfer
                  </button>
                }
              }
            </li>
          }
        </ul>
      }
      <app-admin-pager
        [total]="total()"
        label="entries"
        [page]="page()"
        [pages]="pages()"
        (pageRequested)="pageRequested.emit($event)"
      />
    </section>
  `,
})
export class AdminAuditLogComponent {
  readonly logs = input.required<readonly AuditLogEntity[]>();
  readonly actions = input.required<readonly string[]>();
  readonly loading = input(false);
  readonly total = input(0);
  readonly page = input(0);
  readonly pages = input(0);
  readonly saving = input(false);
  /** Transfer id whose reversal form is open. */
  readonly reversalTarget = input<string | null>(null);
  readonly reversalError = input<string | null>(null);

  readonly actionFilter = model('');
  readonly reversalReason = model('');

  readonly pageRequested = output<number>();
  readonly startReversal = output<string>();
  readonly confirmReversal = output<void>();
  readonly cancelReversal = output<void>();

  protected hasMetadata(log: AuditLogEntity): boolean {
    return !!log.metadata && Object.keys(log.metadata).length > 0;
  }
}

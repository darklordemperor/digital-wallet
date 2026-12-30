import { DatePipe, JsonPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, input, model, output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AuditLogEntity } from '../../../domain/entities/admin/admin.entity';
import { AdminPagerComponent } from './admin-pager.component';
import { AdminReversalFormComponent } from './admin-reversal-form.component';
import { SkeletonComponent } from '../../../shared/ui/skeleton.component';

/** Audit trail with action filter; completed transfers can be reversed from here. */
@Component({
  selector: 'app-admin-audit-log',
  imports: [
    FormsModule,
    DatePipe,
    JsonPipe,
    AdminPagerComponent,
    AdminReversalFormComponent,
    SkeletonComponent,
  ],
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
                  <app-admin-reversal-form
                    class="mt-2 block"
                    [(reason)]="reversalReason"
                    [saving]="saving()"
                    [error]="reversalError()"
                    (confirmed)="confirmReversal.emit()"
                    (cancelled)="cancelReversal.emit()"
                  />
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
  /** Transfer id whose reversal form is open in this list. */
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

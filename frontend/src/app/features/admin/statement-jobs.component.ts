import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { StatementJobRunEntity } from '../../domain/entities/admin/admin.entity';
import { AdminFacade } from './data-access/admin.facade';
import { previousMonth } from './domain/admin-rules';
import { ToastService } from '../../core/errors/toast.service';
import { SkeletonComponent } from '../../shared/ui/skeleton.component';

/** Admin: monthly statement job history and manual run / retry (authorized and audited by the backend). */
@Component({
  selector: 'app-statement-jobs',
  imports: [DatePipe, SkeletonComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section
      class="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm"
      aria-labelledby="stmt-jobs"
    >
      <div class="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h2
            id="stmt-jobs"
            class="text-lg font-semibold text-slate-900"
            i18n="@@statement-jobs.monthly-statement-jobs"
          >
            Monthly statement jobs
          </h2>
          <p class="text-sm text-slate-600" i18n="@@statement-jobs.spring-batch-runs-on-the-1st">
            Spring Batch runs on the 1st at 02:00 Bangkok time.
          </p>
        </div>
        <form class="flex items-end gap-2" (submit)="$event.preventDefault(); run()">
          <label class="text-sm text-slate-700"
            ><ng-container i18n="@@statement-jobs.month">Month</ng-container>
            <input
              type="month"
              [value]="month()"
              (input)="month.set($any($event.target).value)"
              class="ml-1 rounded-lg border border-slate-300 px-2 py-1 text-sm"
            />
          </label>
          <button
            type="submit"
            [disabled]="running() || !month()"
            class="rounded-lg bg-blue-700 px-3 py-1.5 text-sm font-semibold text-white disabled:opacity-50 cursor-pointer"
          >
            @if (running()) {
              <ng-container i18n="@@statement-jobs.running">Running…</ng-container>
            } @else {
              <ng-container i18n="@@statement-jobs.run-retry">Run / retry</ng-container>
            }
          </button>
        </form>
      </div>
      @if (loading()) {
        <div class="mt-4">
          <app-skeleton variant="table" [rows]="3" [columns]="5" />
        </div>
      } @else {
        <table class="mt-4 w-full text-left text-sm">
          <thead class="text-xs uppercase text-slate-500">
            <tr>
              <th class="py-2" i18n="@@statement-jobs.month">Month</th>
              <th i18n="@@statement-jobs.status">Status</th>
              <th i18n="@@statement-jobs.statements">Statements</th>
              <th i18n="@@statement-jobs.finished">Finished</th>
              <th i18n="@@statement-jobs.note">Note</th>
            </tr>
          </thead>
          <tbody>
            @for (job of jobs(); track job.executionId) {
              <tr class="border-t border-slate-100">
                <td class="py-2 font-medium">{{ job.month }}</td>
                <td>
                  <span
                    [class.text-emerald-700]="job.status === 'COMPLETED'"
                    [class.text-red-700]="job.status === 'FAILED'"
                    >{{ job.status }}</span
                  >
                </td>
                <td>{{ job.statementsWritten }}</td>
                <td>{{ job.endTime | date: 'short' }}</td>
                <td class="text-slate-600">{{ job.exitDescription }}</td>
              </tr>
            } @empty {
              <tr>
                <td colspan="5" class="py-3 text-slate-500" i18n="@@statement-jobs.no-runs-yet">
                  No runs yet.
                </td>
              </tr>
            }
          </tbody>
        </table>
      }
    </section>
  `,
})
export class StatementJobsComponent implements OnInit {
  private readonly data = inject(AdminFacade);
  private readonly toasts = inject(ToastService);
  protected readonly jobs = signal<readonly StatementJobRunEntity[]>([]);
  protected readonly loading = signal(true);
  protected readonly running = signal(false);
  protected readonly month = signal(previousMonth(new Date()));

  ngOnInit(): void {
    this.load();
  }

  protected run(): void {
    this.running.set(true);
    this.data.runStatementJob(this.month()).subscribe({
      next: () => {
        this.running.set(false);
        this.load();
      },
      error: (err: unknown) => {
        this.running.set(false);
        this.toasts.reportUnlessGlobal(err, 'Could not run the statement job.');
      },
    });
  }

  private load(): void {
    this.loading.set(true);
    this.data.statementJobs().subscribe({
      next: (jobs) => {
        this.jobs.set(jobs);
        this.loading.set(false);
      },
      error: (err: unknown) => {
        this.loading.set(false);
        this.toasts.reportUnlessGlobal(err, 'Could not load statement jobs.');
      },
    });
  }
}

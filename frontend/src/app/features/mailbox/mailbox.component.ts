import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { MockEmailEntity } from '../../domain/entities/mailbox/mock-email.entity';
import { MailboxFacade } from './data-access/mailbox.facade';
import { ToastService } from '../../core/errors/toast.service';
import { SkeletonComponent } from '../../shared/ui/skeleton.component';

/** Simulated inbox: shows the emails (such as transfer codes) the app "sent" to the signed-in user. */
@Component({
  selector: 'app-mailbox',
  imports: [DatePipe, SkeletonComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="max-w-2xl mx-auto space-y-4">
      <div class="flex items-start justify-between gap-3">
        <div>
          <h1 class="text-2xl font-bold text-slate-900" i18n="@@mailbox.mock-mailbox">
            Mock Mailbox
          </h1>
          <p class="text-sm text-slate-600" i18n="@@mailbox.emails-the-app-would-send-you">
            Emails the app would send you. Nothing is really emailed in this simulation.
          </p>
        </div>
        <button
          type="button"
          (click)="load()"
          class="rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm font-medium text-slate-700 hover:bg-slate-50 cursor-pointer"
          i18n="@@mailbox.refresh"
        >
          Refresh
        </button>
      </div>

      @if (loading()) {
        <app-skeleton variant="list" [rows]="3">
          <ng-container i18n="@@mailbox.loading">Loading…</ng-container>
        </app-skeleton>
      } @else if (mails().length === 0) {
        <p class="text-sm text-slate-500" i18n="@@mailbox.no-emails-yet-start-a-transfer">
          No emails yet. Start a transfer to receive a code.
        </p>
      } @else {
        <ul class="space-y-3">
          @for (m of mails(); track m.id) {
            <li class="bg-white rounded-2xl border border-slate-200 shadow-sm p-4">
              <div class="flex flex-wrap items-baseline justify-between gap-2">
                <p class="font-semibold text-slate-900">{{ m.subject }}</p>
                <time class="text-xs text-slate-500" [attr.datetime]="m.sentAt">{{
                  m.sentAt | date: 'medium'
                }}</time>
              </div>
              <p class="text-xs text-slate-500 mb-2">To: {{ m.to }}</p>
              <p class="text-sm text-slate-700 whitespace-pre-line">{{ m.body }}</p>
            </li>
          }
        </ul>
      }
    </div>
  `,
})
export class MailboxComponent implements OnInit {
  private readonly data = inject(MailboxFacade);
  private readonly toasts = inject(ToastService);

  protected readonly mails = signal<readonly MockEmailEntity[]>([]);
  protected readonly loading = signal(true);

  ngOnInit(): void {
    this.load();
  }

  protected load(): void {
    this.loading.set(true);
    this.data.mockMailbox(20).subscribe({
      next: (mails) => {
        this.mails.set(mails);
        this.loading.set(false);
      },
      error: (err: unknown) => {
        this.loading.set(false);
        this.toasts.reportUnlessGlobal(err, 'Could not load the mailbox.');
      },
    });
  }
}

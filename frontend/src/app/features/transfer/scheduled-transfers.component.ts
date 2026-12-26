import { problemOf } from '../../core/errors/http-error';
import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { BankEntity } from '../../domain/entities/recipient/recipient.entity';
import {
  ScheduleFrequency,
  ScheduledTransferEntity,
} from '../../domain/entities/scheduled/scheduled-transfer.entity';
import { recipientIcon } from '../../shared/recipient/recipient-icon';
import { ScheduledTransfersFacade } from './data-access/scheduled-transfers.facade';
import {
  EMPTY_RECIPIENT,
  RecipientDraft,
  toRecipientInput,
  validateRecipient,
} from '../../shared/recipient/recipient-draft';
import { RecipientFieldsComponent } from '../../shared/recipient/recipient-fields.component';
import { ThbCurrencyPipe } from '../../shared/money/thb-currency.pipe';
import { defaultStartLocal, localInputToIso } from './domain/schedule-time';
import { SkeletonComponent } from '../../shared/ui/skeleton.component';

@Component({
  selector: 'app-scheduled-transfers',
  imports: [
    ThbCurrencyPipe,
    ReactiveFormsModule,
    DatePipe,
    RecipientFieldsComponent,
    SkeletonComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section
      class="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden"
      aria-labelledby="scheduled-heading"
    >
      <div class="p-4 sm:p-5 border-b border-slate-200 flex items-center justify-between gap-3">
        <div>
          <h2
            id="scheduled-heading"
            class="text-lg font-semibold text-slate-900"
            i18n="@@scheduled-transfers.scheduled-transfers"
          >
            Scheduled transfers
          </h2>
          <p
            class="text-xs text-slate-500"
            i18n="@@scheduled-transfers.one-time-or-recurring-run-automatically"
          >
            One-time or recurring, run automatically.
          </p>
        </div>
        <button
          type="button"
          (click)="toggleForm()"
          class="rounded-xl border border-slate-300 bg-white py-2 px-3.5 text-sm font-medium text-slate-700 hover:bg-slate-50 min-h-10 cursor-pointer"
        >
          @if (showForm()) {
            <ng-container i18n="@@scheduled-transfers.close">Close</ng-container>
          } @else {
            <ng-container i18n="@@scheduled-transfers.new-schedule">New schedule</ng-container>
          }
        </button>
      </div>

      @if (showForm()) {
        <form
          [formGroup]="form"
          (ngSubmit)="create()"
          class="p-4 sm:p-5 border-b border-slate-200 grid grid-cols-1 sm:grid-cols-2 gap-3"
          aria-label="New scheduled transfer"
          i18n-aria-label="@@scheduled-transfers.new-scheduled-transfer"
        >
          <div class="sm:col-span-2">
            <app-recipient-fields
              [banks]="banks()"
              [draft]="recipient()"
              (draftChange)="recipient.set($event)"
              idPrefix="sched-recipient"
            />
          </div>
          <div>
            <label
              for="sched-amount"
              class="block text-xs font-medium text-slate-700 mb-1"
              i18n="@@scheduled-transfers.amount-thb"
              >Amount (THB)</label
            >
            <input
              id="sched-amount"
              type="number"
              min="0.01"
              step="0.01"
              placeholder="0.00"
              formControlName="amount"
              class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm min-h-10 placeholder:text-slate-400"
            />
          </div>
          <div>
            <label
              for="sched-frequency"
              class="block text-xs font-medium text-slate-700 mb-1"
              i18n="@@scheduled-transfers.repeat"
              >Repeat</label
            >
            <select
              id="sched-frequency"
              formControlName="frequency"
              class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm min-h-10 bg-white"
            >
              @for (f of frequencies; track f.value) {
                <option [value]="f.value">{{ f.label }}</option>
              }
            </select>
          </div>
          <div>
            <label
              for="sched-start"
              class="block text-xs font-medium text-slate-700 mb-1"
              i18n="@@scheduled-transfers.first-run-your-local-time"
              >First run (your local time)</label
            >
            <input
              id="sched-start"
              type="datetime-local"
              formControlName="startAt"
              class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm min-h-10"
            />
          </div>
          <div>
            <label
              for="sched-note"
              class="block text-xs font-medium text-slate-700 mb-1"
              i18n="@@scheduled-transfers.note-optional"
              >Note (optional)</label
            >
            <input
              id="sched-note"
              formControlName="note"
              maxlength="255"
              class="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm min-h-10"
            />
          </div>
          @if (formError()) {
            <p class="sm:col-span-2 text-sm text-rose-600" role="alert">{{ formError() }}</p>
          }
          @if (otpRequired()) {
            <div class="sm:col-span-2">
              <label
                for="sched-otp"
                class="block text-xs font-medium text-slate-700 mb-1"
                i18n="@@scheduled-transfers.authentication-code-required-for-this-amount"
                >Authentication code (required for this amount)</label
              >
              <input
                id="sched-otp"
                inputmode="numeric"
                autocomplete="one-time-code"
                maxlength="16"
                [value]="otp()"
                (input)="otp.set($any($event.target).value)"
                class="font-money w-40 rounded-xl border border-slate-300 px-3 py-2 text-sm min-h-10"
              />
            </div>
          }
          <div class="sm:col-span-2">
            <button
              type="submit"
              [disabled]="form.invalid || saving()"
              class="btn-wallet-primary rounded-xl py-2.5 px-4 text-sm font-semibold min-h-10 cursor-pointer disabled:opacity-40"
            >
              @if (saving()) {
                <ng-container i18n="@@scheduled-transfers.saving">Saving…</ng-container>
              } @else {
                <ng-container i18n="@@scheduled-transfers.create-schedule"
                  >Create schedule</ng-container
                >
              }
            </button>
          </div>
        </form>
      }

      @if (loading()) {
        <app-skeleton variant="list" [rows]="3" [padded]="true">
          <ng-container i18n="@@scheduled-transfers.loading-schedules">
            Loading schedules…
          </ng-container>
        </app-skeleton>
      } @else if (items().length === 0) {
        <p
          class="p-6 text-sm text-slate-500"
          i18n="@@scheduled-transfers.no-scheduled-transfers-yet"
        >
          No scheduled transfers yet.
        </p>
      } @else {
        <ul class="divide-y divide-slate-100">
          @for (s of items(); track s.id) {
            <li class="px-4 py-3 flex flex-wrap items-center justify-between gap-3 text-sm">
              <div class="min-w-0">
                <p class="font-medium text-slate-900">
                  <span class="font-money">{{ s.amount | thbCurrency }}</span>
                  →
                  <img
                    [src]="icon(s.recipientType, s.recipientBankCode)"
                    alt=""
                    width="16"
                    height="16"
                    loading="lazy"
                    decoding="async"
                    class="inline h-4 w-4 align-text-bottom"
                  />
                  <span class="font-money">{{ s.recipientDisplay }}</span>
                </p>
                <p class="text-xs text-slate-500">
                  {{ frequencyLabel(s.frequency) }} ·
                  @if (s.nextRunAt) {
                    next {{ s.nextRunAt | date: 'medium' }}
                  } @else {
                    no upcoming run
                  }
                  · runs: {{ s.runCount }}
                  @if (s.lastErrorCode) {
                    · <span class="text-rose-600">last run failed: {{ s.lastErrorCode }}</span>
                  }
                </p>
              </div>
              <div class="flex items-center gap-2">
                <span
                  class="inline-block rounded-full border px-2.5 py-0.5 text-xs font-semibold"
                  [class]="statusClass(s)"
                  >{{ s.status }}</span
                >
                @if (s.status === 'ACTIVE') {
                  <button
                    type="button"
                    (click)="pause(s)"
                    [class]="actionButton"
                    i18n="@@scheduled-transfers.pause"
                  >
                    Pause
                  </button>
                }
                @if (s.status === 'PAUSED') {
                  <button
                    type="button"
                    (click)="resume(s)"
                    [class]="actionButton"
                    i18n="@@scheduled-transfers.resume"
                  >
                    Resume
                  </button>
                }
                @if (s.status === 'ACTIVE' || s.status === 'PAUSED' || s.status === 'FAILED') {
                  <button
                    type="button"
                    (click)="cancel(s)"
                    [class]="actionButton"
                    i18n="@@scheduled-transfers.cancel"
                  >
                    Cancel
                  </button>
                }
              </div>
            </li>
          }
        </ul>
      }
      @if (listError()) {
        <p class="px-4 pb-4 text-sm text-rose-600" role="alert">{{ listError() }}</p>
      }
    </section>
  `,
})
export class ScheduledTransfersComponent implements OnInit {
  private readonly data = inject(ScheduledTransfersFacade);
  private readonly fb = inject(FormBuilder);

  protected readonly frequencies: { value: ScheduleFrequency; label: string }[] = [
    { value: 'ONCE', label: 'Once' },
    { value: 'DAILY', label: 'Every day' },
    { value: 'WEEKLY', label: 'Every week' },
    { value: 'MONTHLY', label: 'Every month' },
  ];
  protected readonly actionButton =
    'rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 hover:bg-slate-50 cursor-pointer';

  protected readonly items = signal<readonly ScheduledTransferEntity[]>([]);
  protected readonly loading = signal(true);
  protected readonly showForm = signal(false);
  protected readonly saving = signal(false);
  protected readonly formError = signal<string | null>(null);
  protected readonly listError = signal<string | null>(null);
  protected readonly banks = signal<readonly BankEntity[]>([]);
  protected readonly recipient = signal<RecipientDraft>(EMPTY_RECIPIENT);
  protected readonly icon = recipientIcon;
  protected readonly otpRequired = signal(false);
  protected readonly otp = signal('');

  protected readonly form = this.fb.group({
    amount: [null as number | null, [Validators.required, Validators.min(0.01)]],
    frequency: this.fb.nonNullable.control<ScheduleFrequency>('MONTHLY', Validators.required),
    startAt: this.fb.nonNullable.control(defaultStartLocal(), Validators.required),
    note: this.fb.nonNullable.control(''),
  });

  ngOnInit(): void {
    this.load();
    this.data.banks().subscribe({ next: (banks) => this.banks.set(banks) });
  }

  protected toggleForm(): void {
    this.showForm.update((v) => !v);
    this.formError.set(null);
  }

  protected create(): void {
    const recipientError = validateRecipient(this.recipient(), this.banks());
    if (recipientError) {
      this.formError.set(recipientError);
      return;
    }
    if (this.form.invalid) {
      return;
    }
    const v = this.form.getRawValue();
    this.saving.set(true);
    this.formError.set(null);
    this.data
      .create({
        recipient: toRecipientInput(this.recipient()),
        amount: Number(v.amount),
        note: v.note,
        frequency: v.frequency,
        startAt: localInputToIso(v.startAt),
        ...(this.otp().trim() ? { otp: this.otp().trim() } : {}),
      })
      .subscribe({
        next: (created) => {
          this.items.update((list) => [created, ...list]);
          this.form.reset();
          this.recipient.set(EMPTY_RECIPIENT);
          this.otpRequired.set(false);
          this.otp.set('');
          this.showForm.set(false);
          this.saving.set(false);
        },
        error: (err: unknown) => {
          this.formError.set(this.problemText(err, 'Could not create the schedule.'));
          const code = problemOf(err)?.code;
          if (code === 'MFA_REQUIRED' || code === 'MFA_INVALID') {
            this.otpRequired.set(true);
            this.otp.set('');
          }
          this.saving.set(false);
        },
      });
  }

  protected pause(s: ScheduledTransferEntity): void {
    this.apply(this.data.pause(s.id));
  }

  protected resume(s: ScheduledTransferEntity): void {
    this.apply(this.data.resume(s.id));
  }

  protected cancel(s: ScheduledTransferEntity): void {
    this.apply(this.data.cancel(s.id));
  }

  protected frequencyLabel(f: ScheduleFrequency): string {
    return this.frequencies.find((x) => x.value === f)?.label ?? f;
  }

  protected statusClass(s: ScheduledTransferEntity): string {
    switch (s.status) {
      case 'ACTIVE':
        return 'bg-emerald-50 text-emerald-700 border-emerald-200';
      case 'PAUSED':
        return 'bg-amber-50 text-amber-700 border-amber-200';
      case 'FAILED':
        return 'bg-rose-50 text-rose-700 border-rose-200';
      default:
        return 'bg-slate-50 text-slate-600 border-slate-200';
    }
  }

  private load(): void {
    this.loading.set(true);
    this.data.list().subscribe({
      next: (list) => {
        this.items.set(list);
        this.loading.set(false);
      },
      error: () => {
        this.listError.set('Could not load scheduled transfers.');
        this.loading.set(false);
      },
    });
  }

  private apply(request: ReturnType<ScheduledTransfersFacade['pause']>): void {
    this.listError.set(null);
    request.subscribe({
      next: (updated) =>
        this.items.update((list) => list.map((x) => (x.id === updated.id ? updated : x))),
      error: (err: unknown) =>
        this.listError.set(this.problemText(err, 'Could not update the schedule.')),
    });
  }

  private problemText(err: unknown, fallback: string): string {
    const problem = problemOf(err);
    return problem?.detail ?? fallback;
  }
}

import { DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, inject, output, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { isOutcomeUnknown, problemOf } from '../../core/errors/http-error';
import { formatThb } from '../../shared/money/thb-format';
import { DashboardFacade } from './data-access/dashboard.facade';

/** Top-up without a card. A retry sends the same Idempotency-Key, so it credits at most once. */
@Component({
  selector: 'app-instant-topup',
  imports: [ReactiveFormsModule, DecimalPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (success(); as msg) {
      <div
        role="status"
        class="mb-4 rounded-xl bg-emerald-50 border border-emerald-200 px-3.5 py-2.5 text-xs text-emerald-800"
      >
        {{ msg }}
      </div>
    }
    @if (error(); as err) {
      <div
        role="alert"
        class="mb-4 rounded-xl bg-red-50 border border-red-200 px-3.5 py-2.5 text-xs text-red-700"
      >
        {{ err }}
      </div>
    }

    <div class="grid grid-cols-3 gap-2 mb-4">
      @for (preset of presetAmounts; track preset) {
        <button
          type="button"
          (click)="applyPreset(preset)"
          class="rounded-xl border border-slate-200 py-2 text-xs font-semibold text-slate-700 hover:border-blue-400 hover:text-blue-700 hover:bg-sky-50 transition-colors min-h-10 cursor-pointer"
        >
          +{{ preset | number }}
        </button>
      }
    </div>

    <form [formGroup]="form" (ngSubmit)="submit()" class="space-y-3" novalidate>
      <div>
        <label
          for="topup-amount"
          class="block text-xs font-medium text-slate-700 mb-1"
          i18n="@@dashboard.amount-thb"
        >
          Amount (THB)
        </label>
        <input
          id="topup-amount"
          type="number"
          step="0.01"
          min="0.01"
          formControlName="amount"
          class="font-money w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500"
        />
      </div>
      <button
        type="submit"
        [disabled]="submitting() || form.invalid"
        class="w-full btn-wallet-primary rounded-xl py-2.5 px-4 text-sm font-semibold min-h-11 cursor-pointer"
      >
        @if (submitting()) {
          <ng-container i18n="@@dashboard.processing">Processing...</ng-container>
        } @else {
          <ng-container i18n="@@dashboard.top-up-now">Top Up Now</ng-container>
        }
      </button>
    </form>
  `,
})
export class InstantTopupComponent {
  private readonly data = inject(DashboardFacade);
  private readonly fb = inject(FormBuilder);

  readonly completed = output<void>();

  protected readonly presetAmounts = [500, 1000, 5000];
  protected readonly submitting = signal(false);
  protected readonly success = signal<string | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly form = this.fb.nonNullable.group({
    amount: [1000, [Validators.required, Validators.min(0.01)]],
  });

  private idempotencyKey = this.data.generateIdempotencyKey('topup');

  constructor() {
    // Another amount is another top-up: it needs a new key.
    this.form.valueChanges.subscribe(() => {
      this.idempotencyKey = this.data.generateIdempotencyKey('topup');
    });
  }

  protected applyPreset(amount: number): void {
    this.form.controls.amount.setValue(amount);
    this.success.set(null);
    this.error.set(null);
  }

  protected submit(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.submitting.set(true);
    this.success.set(null);
    this.error.set(null);

    const amount = Number(this.form.controls.amount.value);
    this.data.topup(amount, this.idempotencyKey).subscribe({
      next: (res) => {
        this.submitting.set(false);
        this.success.set(`Credited ${formatThb(res.amount)} successfully.`);
        this.idempotencyKey = this.data.generateIdempotencyKey('topup');
        this.completed.emit();
      },
      error: (err: unknown) => {
        this.submitting.set(false);
        if (isOutcomeUnknown(err)) {
          // Same Idempotency-Key is kept, so "Top up now" again credits at most once.
          this.error.set(
            'We could not confirm the top-up because the connection dropped. Press "Top up now" again ' +
              'with the same amount to check; it will never be credited twice.',
          );
          return;
        }
        const detail = problemOf(err)?.detail;
        this.error.set(detail ?? 'Top-up failed. You can safely retry.');
      },
    });
  }
}

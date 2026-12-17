import { DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ProblemDetail, TransferResponse, WalletSummary } from '../../core/models/wallet.models';
import { WalletApiService } from '../../core/services/wallet-api.service';

@Component({
  selector: 'app-transfer',
  imports: [ReactiveFormsModule, DecimalPipe, RouterLink],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="max-w-2xl mx-auto space-y-6">
      <div>
        <h1 class="text-2xl font-bold text-slate-900">Transfer Money</h1>
        <p class="text-sm text-slate-600">
          Send THB instantly by recipient email with confirmation and idempotency protection.
        </p>
      </div>

      <!-- Compact Balance Strip -->
      @if (wallet(); as w) {
        <div
          class="bg-wallet-hero text-white rounded-2xl px-6 py-4 flex items-center justify-between shadow-sm"
        >
          <span class="text-xs uppercase tracking-wider text-sky-200 font-semibold">
            Available Balance
          </span>
          <span class="font-money text-xl font-bold">
            {{ w.balance | number: '1.2-2' }} {{ w.currency }}
          </span>
        </div>
      }

      @if (completedTransfer(); as tx) {
        <section
          class="bg-white rounded-2xl border border-emerald-200 shadow-sm p-6 sm:p-8 space-y-5"
        >
          <div class="flex items-center gap-3">
            <div
              class="h-10 w-10 rounded-full bg-emerald-100 text-emerald-700 flex items-center justify-center font-bold"
            >
              ✓
            </div>
            <div>
              <h2 class="text-lg font-bold text-slate-900">Transfer Completed</h2>
              <p class="text-xs text-slate-500">Ref: {{ tx.transferId }}</p>
            </div>
          </div>

          <dl class="bg-slate-50 rounded-xl p-4 space-y-2.5 text-sm">
            <div class="flex justify-between gap-4">
              <dt class="text-slate-600">Recipient</dt>
              <dd class="font-medium text-slate-900">{{ tx.recipientEmail }}</dd>
            </div>
            <div class="flex justify-between gap-4">
              <dt class="text-slate-600">Amount</dt>
              <dd class="font-money font-semibold text-red-600">
                -{{ tx.amount | number: '1.2-2' }} THB
              </dd>
            </div>
            <div class="flex justify-between gap-4">
              <dt class="text-slate-600">Balance After</dt>
              <dd class="font-money font-semibold text-slate-900">
                {{ tx.balanceAfter | number: '1.2-2' }} THB
              </dd>
            </div>
            @if (tx.note) {
              <div class="flex justify-between gap-4">
                <dt class="text-slate-600">Note</dt>
                <dd class="text-slate-900">{{ tx.note }}</dd>
              </div>
            }
          </dl>

          <div class="flex flex-col sm:flex-row gap-3">
            <button
              type="button"
              (click)="startNewTransfer()"
              class="flex-1 btn-wallet-primary rounded-xl py-3 px-4 text-sm font-semibold min-h-12 cursor-pointer"
            >
              Make Another Transfer
            </button>
            <a
              routerLink="/dashboard"
              class="flex-1 inline-flex items-center justify-center rounded-xl border border-slate-300 bg-white py-3 px-4 text-sm font-semibold text-slate-700 hover:bg-slate-50 min-h-12"
            >
              Back to Dashboard
            </a>
          </div>
        </section>
      } @else if (step() === 'confirm') {
        <!-- Step 2: Confirm Transfer -->
        <section
          class="bg-white rounded-2xl border border-slate-200 shadow-sm p-6 sm:p-8 space-y-5"
        >
          <div>
            <h2 class="text-lg font-bold text-slate-900">Confirm Transfer Details</h2>
            <p class="text-sm text-slate-600">Please review carefully before sending.</p>
          </div>

          @if (errorMessage(); as error) {
            <div
              role="alert"
              class="rounded-xl bg-red-50 border border-red-200 px-4 py-3 text-sm text-red-700"
            >
              {{ error }}
            </div>
          }

          <dl class="bg-slate-50 rounded-xl p-4 space-y-3 text-sm">
            <div class="flex justify-between gap-4">
              <dt class="text-slate-600">Recipient</dt>
              <dd class="font-semibold text-slate-900">{{ form.controls.recipientEmail.value }}</dd>
            </div>
            <div class="flex justify-between gap-4">
              <dt class="text-slate-600">Amount</dt>
              <dd class="font-money text-base font-bold text-slate-900">
                {{ form.controls.amount.value | number: '1.2-2' }} THB
              </dd>
            </div>
            @if (form.controls.note.value.trim()) {
              <div class="flex justify-between gap-4">
                <dt class="text-slate-600">Note</dt>
                <dd class="text-slate-900">{{ form.controls.note.value.trim() }}</dd>
              </div>
            }
          </dl>

          <div class="flex flex-col sm:flex-row gap-3">
            <button
              type="button"
              (click)="backToEdit()"
              [disabled]="submitting()"
              class="sm:w-1/3 rounded-xl border border-slate-300 bg-white py-3 px-4 text-sm font-semibold text-slate-700 hover:bg-slate-50 min-h-12 cursor-pointer"
            >
              Edit
            </button>
            <button
              type="button"
              (click)="confirmTransfer()"
              [disabled]="submitting()"
              class="sm:flex-1 btn-wallet-primary rounded-xl py-3 px-4 text-sm font-semibold min-h-12 cursor-pointer"
            >
              {{ submitting() ? 'Sending...' : 'Confirm & Send' }}
            </button>
          </div>
        </section>
      } @else {
        <!-- Step 1: Transfer Form -->
        <section class="bg-white rounded-2xl border border-slate-200 shadow-sm p-6 sm:p-8">
          <form [formGroup]="form" (ngSubmit)="proceedToConfirm()" class="space-y-4" novalidate>
            <div>
              <label for="tx-recipient" class="block text-sm font-medium text-slate-700 mb-1.5">
                Recipient email
              </label>
              <input
                id="tx-recipient"
                type="email"
                formControlName="recipientEmail"
                placeholder="bob@example.com"
                class="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500"
              />
              @if (form.controls.recipientEmail.touched && form.controls.recipientEmail.invalid) {
                <p class="mt-1 text-xs text-red-600">Enter a valid recipient email.</p>
              }
            </div>

            <div>
              <label for="tx-amount" class="block text-sm font-medium text-slate-700 mb-1.5">
                Amount (THB)
              </label>
              <input
                id="tx-amount"
                type="number"
                step="0.01"
                min="0.01"
                formControlName="amount"
                class="font-money w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500"
              />
              @if (form.controls.amount.touched && form.controls.amount.invalid) {
                <p class="mt-1 text-xs text-red-600">Enter an amount greater than 0.00.</p>
              }
            </div>

            <div>
              <label for="tx-note" class="block text-sm font-medium text-slate-700 mb-1.5">
                Note (optional)
              </label>
              <input
                id="tx-note"
                type="text"
                maxlength="255"
                formControlName="note"
                placeholder="Lunch split, rent, etc."
                class="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500"
              />
            </div>

            <button
              type="submit"
              class="w-full btn-wallet-primary rounded-xl py-3 px-4 text-sm font-semibold min-h-12 cursor-pointer"
            >
              Review Transfer
            </button>
          </form>
        </section>
      }
    </div>
  `,
})
export class TransferComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly api = inject(WalletApiService);

  protected readonly wallet = signal<WalletSummary | null>(null);
  protected readonly step = signal<'form' | 'confirm'>('form');
  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly completedTransfer = signal<TransferResponse | null>(null);

  // Exposed for unit testing idempotency-key lifecycle
  readonly idempotencyKey = signal<string>('');

  protected readonly form = this.fb.nonNullable.group({
    recipientEmail: ['', [Validators.required, Validators.email]],
    amount: [0, [Validators.required, Validators.min(0.01)]],
    note: ['', [Validators.maxLength(255)]],
  });

  constructor() {
    this.renewIdempotencyKey();
    // Renew key whenever the user changes transfer fields
    this.form.valueChanges.subscribe(() => {
      this.renewIdempotencyKey();
      this.errorMessage.set(null);
    });
  }

  ngOnInit(): void {
    this.loadWallet();
  }

  protected proceedToConfirm(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.errorMessage.set(null);
    this.step.set('confirm');
  }

  protected backToEdit(): void {
    this.errorMessage.set(null);
    this.step.set('form');
  }

  protected confirmTransfer(): void {
    if (this.form.invalid) {
      return;
    }
    this.submitting.set(true);
    this.errorMessage.set(null);

    const { recipientEmail, amount, note } = this.form.getRawValue();
    // Reuse the current idempotency key on retries
    this.api.transfer(recipientEmail, Number(amount), note, this.idempotencyKey()).subscribe({
      next: (res) => {
        this.submitting.set(false);
        this.completedTransfer.set(res);
        // Renew key after a successful transfer
        this.renewIdempotencyKey();
        this.loadWallet();
      },
      error: (err: unknown) => {
        this.submitting.set(false);
        const detail =
          err instanceof HttpErrorResponse ? (err.error as ProblemDetail | null)?.detail : null;
        this.errorMessage.set(detail ?? 'Transfer failed. You can safely retry.');
      },
    });
  }

  protected startNewTransfer(): void {
    this.completedTransfer.set(null);
    this.step.set('form');
    this.form.reset({ recipientEmail: '', amount: 0, note: '' });
    this.renewIdempotencyKey();
  }

  private renewIdempotencyKey(): void {
    this.idempotencyKey.set(this.api.generateIdempotencyKey('tx'));
  }

  private loadWallet(): void {
    this.api.getMyWallet().subscribe({
      next: (w) => this.wallet.set(w),
    });
  }
}

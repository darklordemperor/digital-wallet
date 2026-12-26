import { DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  OnInit,
  inject,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { merge, timer } from 'rxjs';
import { problemOf } from '../../core/errors/http-error';
import { WalletFacade } from '../../core/state/wallet';
import { BankTransferEntity } from '../../domain/entities/bank-transfer/bank-transfer.entity';
import { MockEmailEntity } from '../../domain/entities/mailbox/mock-email.entity';
import { TransferOtpEntity } from '../../domain/entities/transfer/transfer.entity';
import { ThbCurrencyPipe } from '../../shared/money/thb-currency.pipe';
import { waitForEmail } from '../../shared/mock-email/wait-for-email';
import { BankTransfersFacade } from './data-access/bank-transfers.facade';
import { OtpEmailBannerComponent } from './ui/otp-email-banner.component';

const REFRESH_MS = 3000;

/**
 * Transfers to another bank. The money leaves the wallet at once, but whether it arrived is known later: the list shows
 * that, and asks again while something is open.
 */
@Component({
  selector: 'app-bank-transfers',
  imports: [DatePipe, OtpEmailBannerComponent, ReactiveFormsModule, ThbCurrencyPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (email(); as mail) {
      <app-otp-email-banner
        [banner]="mail"
        (dismissed)="email.set(null)"
        (codeUsed)="useCode($event)"
      />
    }
    <section
      class="bg-white rounded-2xl border border-slate-200 shadow-sm overflow-hidden"
      aria-labelledby="bank-transfers-heading"
    >
      <div class="p-4 sm:p-5 border-b border-slate-200">
        <h2
          id="bank-transfers-heading"
          class="text-lg font-semibold text-slate-900"
          i18n="@@bank-transfers.title"
        >
          To another bank
        </h2>
        <p class="text-xs text-slate-600" i18n="@@bank-transfers.hint">
          Can take a few minutes. If the other bank does not accept it, the money comes back.
        </p>
      </div>

      <form
        [formGroup]="form"
        (ngSubmit)="submit()"
        class="p-4 sm:p-5 border-b border-slate-200 grid grid-cols-1 sm:grid-cols-2 gap-3"
        aria-labelledby="bank-transfers-heading"
      >
        <div>
          <label
            for="bank-account"
            class="block text-xs font-medium text-slate-700 mb-1"
            i18n="@@bank-transfers.account"
            >Account at the other bank (10 digits)</label
          >
          <input
            id="bank-account"
            inputmode="numeric"
            autocomplete="off"
            maxlength="13"
            formControlName="accountNumber"
            class="font-money w-full rounded-xl border border-slate-300 px-3 py-2 text-sm min-h-10"
          />
        </div>
        <div>
          <label
            for="bank-amount"
            class="block text-xs font-medium text-slate-700 mb-1"
            i18n="@@bank-transfers.amount"
            >Amount to send (THB)</label
          >
          <input
            id="bank-amount"
            type="number"
            min="0.01"
            step="0.01"
            formControlName="amount"
            class="font-money w-full rounded-xl border border-slate-300 px-3 py-2 text-sm min-h-10"
          />
        </div>
        @if (code(); as asked) {
          <div class="sm:col-span-2">
            <label for="bank-otp" class="block text-xs font-medium text-slate-700 mb-1">
              @if (asked.method === 'EMAIL') {
                <ng-container i18n="@@bank-transfers.code-email"
                  >Code from the email with reference {{ asked.reference }}</ng-container
                >
              } @else {
                <ng-container i18n="@@bank-transfers.code-app"
                  >Code from your authenticator app</ng-container
                >
              }
            </label>
            <input
              id="bank-otp"
              inputmode="numeric"
              autocomplete="one-time-code"
              maxlength="6"
              formControlName="otp"
              class="font-money w-40 rounded-xl border border-slate-300 px-3 py-2 text-sm min-h-10"
            />
          </div>
        }
        @if (error(); as text) {
          <p class="sm:col-span-2 text-sm text-rose-600" role="alert">{{ text }}</p>
        }
        <div class="sm:col-span-2">
          <button
            type="submit"
            [disabled]="form.invalid || busy()"
            class="btn-wallet-primary rounded-xl py-2.5 px-4 text-sm font-semibold min-h-10 cursor-pointer disabled:opacity-40"
          >
            @if (code()) {
              <ng-container i18n="@@bank-transfers.confirm">Confirm and send</ng-container>
            } @else {
              <ng-container i18n="@@bank-transfers.send">Send to the other bank</ng-container>
            }
          </button>
        </div>
      </form>

      @if (items().length > 0) {
        <ul class="divide-y divide-slate-100" aria-live="polite">
          @for (transfer of items(); track transfer.id) {
            <li
              class="px-4 py-3 flex flex-wrap items-center justify-between gap-3 text-sm"
              data-testid="bank-transfer"
            >
              <div class="min-w-0">
                <p class="font-medium text-slate-900 font-money">
                  {{ transfer.amount | thbCurrency }} → {{ transfer.accountDisplay }}
                </p>
                <p class="text-xs text-slate-600">
                  {{ transfer.createdAt | date: 'medium' }}
                  @if (transfer.failureReason) {
                    · {{ transfer.failureReason }}
                  }
                </p>
              </div>
              <span
                class="inline-block rounded-full border px-2.5 py-0.5 text-xs font-semibold"
                [class]="statusClass(transfer)"
              >
                @switch (transfer.status) {
                  @case ('PENDING') {
                    <ng-container i18n="@@bank-transfers.pending">On its way</ng-container>
                  }
                  @case ('COMPLETED') {
                    <ng-container i18n="@@bank-transfers.completed">Arrived</ng-container>
                  }
                  @case ('REFUNDED') {
                    <ng-container i18n="@@bank-transfers.refunded">Money returned</ng-container>
                  }
                }
              </span>
            </li>
          }
        </ul>
      }
    </section>
  `,
})
export class BankTransfersComponent implements OnInit {
  private readonly data = inject(BankTransfersFacade);
  private readonly wallet = inject(WalletFacade);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly items = signal<readonly BankTransferEntity[]>([]);
  protected readonly code = signal<TransferOtpEntity | null>(null);
  protected readonly email = signal<MockEmailEntity | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected readonly form = inject(FormBuilder).nonNullable.group({
    accountNumber: ['', [Validators.required, Validators.pattern(/^(\d[\s-]*){10}$/)]],
    amount: [null as number | null, [Validators.required, Validators.min(0.01)]],
    otp: [''],
  });

  /** Kept while the same transfer is tried again, so that a lost answer does not send the money twice. */
  private key = this.data.newKey();

  ngOnInit(): void {
    this.load();
    // Another account or amount is another transfer, which the old code does not confirm.
    merge(this.form.controls.accountNumber.valueChanges, this.form.controls.amount.valueChanges)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(() => {
        this.key = this.data.newKey();
        this.code.set(null);
        this.email.set(null);
      });
  }

  protected submit(): void {
    if (this.form.invalid || this.busy()) {
      return;
    }
    this.error.set(null);
    this.busy.set(true);
    const { accountNumber, amount } = this.form.getRawValue();
    if (this.code()) {
      this.send();
      return;
    }
    this.data.requestOtp(accountNumber, Number(amount)).subscribe({
      next: (asked) => {
        if (asked.method === 'NONE') {
          this.send();
          return;
        }
        this.busy.set(false);
        this.form.controls.otp.reset();
        this.code.set(asked);
        this.showEmail(asked.reference);
      },
      error: (err: unknown) => this.fail(err),
    });
  }

  protected useCode(code: string): void {
    this.form.controls.otp.setValue(code);
    this.email.set(null);
  }

  protected statusClass(transfer: BankTransferEntity): string {
    switch (transfer.status) {
      case 'PENDING':
        return 'bg-amber-50 text-amber-800 border-amber-200';
      case 'COMPLETED':
        return 'bg-emerald-50 text-emerald-700 border-emerald-200';
      case 'REFUNDED':
        return 'bg-slate-50 text-slate-700 border-slate-200';
    }
  }

  private send(): void {
    const { accountNumber, amount, otp } = this.form.getRawValue();
    this.data
      .create(
        {
          accountNumber,
          amount: Number(amount),
          note: null,
          ...(otp.trim() ? { otp: otp.trim() } : {}),
          otpChallengeId: this.code()?.challengeId ?? null,
        },
        this.key,
      )
      .subscribe({
        next: () => {
          this.busy.set(false);
          this.form.reset();
          this.load();
          this.wallet.moneyMoved();
        },
        error: (err: unknown) => this.fail(err),
      });
  }

  private showEmail(reference: string | null): void {
    if (!reference) {
      return;
    }
    waitForEmail(this.data, reference)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((mail) => {
        if (this.code()?.reference === reference) {
          this.email.set(mail);
        }
      });
  }

  private load(): void {
    this.data.list().subscribe({
      next: (list) => {
        const wasOpen = this.items().some((transfer) => transfer.status === 'PENDING');
        const open = list.some((transfer) => transfer.status === 'PENDING');
        this.items.set(list);
        if (open) {
          timer(REFRESH_MS)
            .pipe(takeUntilDestroyed(this.destroyRef))
            .subscribe(() => this.load());
        } else if (wasOpen) {
          this.wallet.moneyMoved();
        }
      },
      // The form still works, and the next transfer loads the list again.
      error: () => undefined,
    });
  }

  private fail(err: unknown): void {
    this.busy.set(false);
    this.error.set(
      problemOf(err)?.detail ??
        $localize`:@@bank-transfers.failed:That did not work. You can safely try again.`,
    );
  }
}

import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import {
  BankEntity,
  RecipientPreviewEntity,
  SavedRecipientEntity,
} from '../../domain/entities/recipient/recipient.entity';
import { DailyLimitEntity } from '../../domain/entities/wallet/wallet.entity';
import { MockEmailEntity } from '../../domain/entities/mailbox/mock-email.entity';
import {
  TransferOtpEntity,
  TransferResultEntity,
} from '../../domain/entities/transfer/transfer.entity';
import { UserProfileEntity } from '../../domain/entities/account/account.entity';
import { waitForEmail } from '../../shared/mock-email/wait-for-email';
import { recipientIcon } from '../../shared/recipient/recipient-icon';
import { TransferFacade } from './data-access/transfer.facade';
import {
  EMPTY_RECIPIENT,
  RecipientDraft,
  formatRecipientValue,
  toRecipientInput,
  validateRecipient,
} from '../../shared/recipient/recipient-draft';
import { RecipientFieldsComponent } from '../../shared/recipient/recipient-fields.component';
import { RecipientAutocompleteComponent } from '../../shared/recipient/recipient-autocomplete.component';
import { BankTransfersComponent } from './bank-transfers.component';
import { ScheduledTransfersComponent } from './scheduled-transfers.component';
import { TransferSessionService } from './data-access/transfer-session.service';
import { isOutcomeUnknown, problemOf } from '../../core/errors/http-error';
import { ThbCurrencyPipe } from '../../shared/money/thb-currency.pipe';
import { WalletFacade } from '../../core/state/wallet';
import { OtpEmailBannerComponent } from './ui/otp-email-banner.component';
import { TransferConfirmComponent } from './ui/transfer-confirm.component';
import { TransferOtpModalComponent } from './ui/transfer-otp-modal.component';
import { SkeletonComponent } from '../../shared/ui/skeleton.component';
import {
  OUTCOME_UNKNOWN_MESSAGE,
  isSavedRecipient,
  maxRecipientLength,
  needsCode,
  otpRecoveryFor,
} from './domain/transfer-rules';

@Component({
  selector: 'app-transfer',
  imports: [
    RecipientAutocompleteComponent,
    ThbCurrencyPipe,
    ReactiveFormsModule,
    BankTransfersComponent,
    ScheduledTransfersComponent,
    RecipientFieldsComponent,
    TransferConfirmComponent,
    OtpEmailBannerComponent,
    TransferOtpModalComponent,
    SkeletonComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="max-w-2xl mx-auto space-y-6">
      <div>
        <h1 class="text-2xl font-bold text-slate-900" i18n="@@transfer.title">Transfer Money</h1>
        <p class="text-sm text-slate-600" i18n="@@transfer.send-thb-to-a-bank-account">
          Send THB to a bank account. Review the recipient's details before confirming.
        </p>
      </div>

      <!-- Compact Balance Strip -->
      @if (loadingWallet()) {
        <app-skeleton variant="strip" />
      } @else if (wallet(); as w) {
        <div
          class="bg-wallet-hero text-white rounded-2xl px-6 py-4 flex items-center justify-between shadow-sm"
        >
          <span
            class="text-xs uppercase tracking-wider text-sky-200 font-semibold"
            i18n="@@transfer.available-balance"
          >
            Available Balance
          </span>
          <span class="font-money text-xl font-bold">
            {{ w.balance | thbCurrency }}
          </span>
        </div>
      }
      @if (dailyLimit(); as limit) {
        <p class="text-xs text-slate-600 -mt-3 px-1" data-testid="daily-limit">
          Daily limit: {{ limit.remainingToday | thbCurrency: 'none' }} of
          {{ limit.dailyLimit | thbCurrency }} left today
        </p>
      }

      @if (step() === 'confirm' && preview(); as p) {
        <!-- Step 2: Confirm Transfer Details (Profile + Bank Account, then Confirm -> OTP Modal) -->
        <app-transfer-confirm
          [preview]="p"
          [banks]="banks()"
          [senderProfile]="senderProfile()"
          [walletFullName]="wallet()?.fullName"
          [amount]="form.controls.amount.value"
          [note]="form.controls.note.value"
          [errorMessage]="errorMessage()"
          [alreadySaved]="isSaved()"
          [sendingOtp]="sendingOtp()"
          [submitting]="submitting()"
          [(saveRecipient)]="saveRecipient"
          [(nickname)]="nickname"
          (back)="backToEdit()"
          (confirmRequested)="openConfirmModal()"
        />
      } @else {
        <!-- Step 1: Transfer Form -->
        <section
          class="bg-white rounded-2xl border border-slate-200 shadow-sm p-6 sm:p-8 space-y-5"
        >
          @if (saved().length > 0) {
            <app-recipient-autocomplete [banks]="banks()" (selected)="useSaved($event)" />
          }
          @if (savedBankRecipients().length > 0) {
            <div>
              <p class="text-sm font-medium text-slate-700 mb-2" i18n="@@transfer.saved-recipients">
                Saved recipients
              </p>
              <ul class="flex flex-wrap gap-2">
                @for (s of savedBankRecipients(); track s.id) {
                  <li>
                    <button
                      type="button"
                      (click)="useSaved(s)"
                      class="flex items-center gap-2 rounded-full border border-slate-300 bg-white pl-1 pr-3 py-1 text-sm hover:bg-slate-50 cursor-pointer"
                    >
                      <img
                        [src]="icon(s.type, s.bankCode)"
                        alt=""
                        width="24"
                        height="24"
                        loading="lazy"
                        decoding="async"
                        class="h-6 w-6"
                      />
                      <span class="font-medium text-slate-900">{{ s.nickname }}</span>
                      <span class="text-xs text-slate-500 font-money">{{ s.display }}</span>
                    </button>
                  </li>
                }
              </ul>
            </div>
          }

          @if (errorMessage(); as error) {
            <div
              role="alert"
              class="rounded-xl bg-red-50 border border-red-200 px-4 py-3 text-sm text-red-700"
            >
              {{ error }}
            </div>
          }

          <form [formGroup]="form" (ngSubmit)="proceedToConfirm()" class="space-y-4" novalidate>
            <app-recipient-fields
              [banks]="banks()"
              [draft]="recipient()"
              (draftChange)="onRecipientChange($event)"
              idPrefix="tx-recipient"
            />

            <div>
              <label
                for="tx-amount"
                class="block text-sm font-medium text-slate-700 mb-1.5"
                i18n="@@transfer.amount-thb"
              >
                Amount (THB)
              </label>
              <input
                id="tx-amount"
                type="number"
                step="0.01"
                min="0.01"
                placeholder="0.00"
                formControlName="amount"
                class="font-money w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm text-slate-900 placeholder:text-slate-400 focus:outline-none focus:ring-2 focus:ring-blue-500"
              />
              @if (form.controls.amount.touched && form.controls.amount.invalid) {
                <p
                  class="mt-1 text-xs text-red-600"
                  i18n="@@transfer.enter-an-amount-greater-than-0"
                >
                  Enter an amount greater than 0.00.
                </p>
              }
            </div>

            <div>
              <label
                for="tx-note"
                class="block text-sm font-medium text-slate-700 mb-1.5"
                i18n="@@transfer.note-optional"
              >
                Note (optional)
              </label>
              <input
                id="tx-note"
                type="text"
                maxlength="255"
                formControlName="note"
                placeholder="Lunch split, rent, etc."
                i18n-placeholder="@@transfer.lunch-split-rent-etc"
                class="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm text-slate-900 focus:outline-none focus:ring-2 focus:ring-blue-500"
              />
            </div>

            <button
              type="submit"
              [disabled]="lookingUp()"
              class="w-full btn-wallet-primary rounded-xl py-3 px-4 text-sm font-semibold min-h-12 cursor-pointer"
            >
              @if (lookingUp()) {
                <ng-container i18n="@@transfer.checking">Checking recipient…</ng-container>
              } @else {
                <ng-container i18n="@@transfer.review">Review Transfer</ng-container>
              }
            </button>
          </form>
        </section>

        <app-bank-transfers />
        <app-scheduled-transfers />
      }
    </div>

    <!-- Simulated Push Email Notification Banner (above the OTP modal so user never has to close the modal) -->
    @if (emailBanner(); as banner) {
      <app-otp-email-banner
        [banner]="banner"
        (dismissed)="emailBanner.set(null)"
        (codeUsed)="useOtpCode($event)"
      />
    }

    <!-- OTP Verification Modal -->
    @if (otpModalOpen()) {
      <app-transfer-otp-modal
        [otpInfo]="otpInfo()"
        [errorMessage]="errorMessage()"
        [submitting]="submitting()"
        [sendingOtp]="sendingOtp()"
        [mail]="mail()"
        [needsCode]="needsCode()"
        [outcomeUnknown]="outcomeUnknown()"
        [(otp)]="otp"
        (closed)="closeOtpModal()"
        (mailToggled)="toggleMail()"
        (resendRequested)="requestOtp(true)"
        (codeUsed)="useOtpCode($event)"
        (confirmRequested)="confirmTransfer()"
      />
    }
  `,
})
export class TransferComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly data = inject(TransferFacade);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly transferSession = inject(TransferSessionService);

  private readonly walletFacade = inject(WalletFacade);
  protected readonly wallet = this.walletFacade.wallet;
  protected readonly loadingWallet = computed(
    () => this.walletFacade.loading() && this.wallet() === null,
  );
  protected readonly senderProfile = signal<UserProfileEntity | null>(null);
  protected readonly dailyLimit = signal<DailyLimitEntity | null>(null);
  protected readonly banks = signal<readonly BankEntity[]>([]);
  protected readonly saved = signal<readonly SavedRecipientEntity[]>([]);
  // PromptPay chips hidden while PromptPay QR flow is commented out.
  protected readonly savedBankRecipients = computed(() =>
    this.saved().filter((s) => s.type === 'BANK_ACCOUNT'),
  );
  protected readonly recipient = signal<RecipientDraft>(EMPTY_RECIPIENT);
  protected readonly preview = signal<RecipientPreviewEntity | null>(null);
  protected readonly step = signal<'form' | 'confirm'>('form');
  protected readonly lookingUp = signal(false);
  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  /** The last attempt may or may not have moved money (connection lost). Re-sending the same key settles it. */
  protected readonly outcomeUnknown = signal(false);
  protected readonly saveRecipient = signal(false);
  protected readonly nickname = signal('');
  protected readonly otpRequired = signal(false);
  protected readonly otpInfo = signal<TransferOtpEntity | null>(null);
  protected readonly otpModalOpen = signal(false);
  protected readonly sendingOtp = signal(false);
  protected readonly mail = signal<MockEmailEntity | null>(null);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly emailBanner = signal<MockEmailEntity | null>(null);
  protected readonly otp = signal('');

  // Exposed for unit testing idempotency-key lifecycle
  readonly idempotencyKey = signal<string>('');

  protected readonly form = this.fb.group({
    amount: [null as number | null, [Validators.required, Validators.min(0.01)]],
    note: this.fb.nonNullable.control('', [Validators.maxLength(255)]),
  });

  protected readonly icon = recipientIcon;

  constructor() {
    this.renewIdempotencyKey();
    // A different amount or note is a different transfer: it needs a new key.
    this.form.valueChanges.subscribe(() => {
      this.renewIdempotencyKey();
      this.errorMessage.set(null);
    });
  }

  ngOnInit(): void {
    this.loadWallet();
    this.data.getProfile().subscribe({
      next: (p) => this.senderProfile.set(p),
      error: () => undefined,
    });
    const favoriteId = this.route.snapshot.queryParamMap.get('favorite');
    if (favoriteId) {
      this.transferSession.clear();
      this.prefillFromFavorite(favoriteId);
    } else {
      this.restorePending();
    }
    this.data.banks().subscribe({ next: (banks) => this.banks.set(banks) });
    this.loadSaved();
  }

  /** Opened from a dashboard favorite: fill recipient, amount and note; a code is still required. */
  private prefillFromFavorite(id: string): void {
    this.data.listFavorites().subscribe({
      next: (favorites) => {
        const fav = favorites.find((f) => f.id === id);
        if (!fav || fav.recipientType === 'EMAIL') {
          return;
        }
        this.recipient.set({
          type: fav.recipientType,
          bankCode: fav.bankCode,
          value: fav.recipientValue,
        });
        this.form.patchValue({ amount: fav.amount, note: fav.note ?? '' });
      },
    });
  }

  protected onRecipientChange(draft: RecipientDraft): void {
    this.recipient.set(draft);
    this.renewIdempotencyKey();
    this.errorMessage.set(null);
  }

  protected useSaved(s: SavedRecipientEntity): void {
    const limit = maxRecipientLength(this.banks(), s.type, s.bankCode);
    const formatted = formatRecipientValue(s.type, s.bankCode, s.value, limit);
    this.onRecipientChange({ type: s.type, bankCode: s.bankCode, value: formatted });
  }

  protected isSaved(): boolean {
    return isSavedRecipient(this.saved(), toRecipientInput(this.recipient()));
  }

  protected proceedToConfirm(): void {
    const recipientError = validateRecipient(this.recipient(), this.banks());
    if (recipientError || this.form.invalid) {
      this.form.markAllAsTouched();
      this.errorMessage.set(recipientError ?? 'Enter an amount greater than 0.00.');
      return;
    }
    this.errorMessage.set(null);
    this.lookingUp.set(true);
    this.data.lookup(toRecipientInput(this.recipient())).subscribe({
      next: (preview) => {
        this.lookingUp.set(false);
        this.preview.set(preview);
        this.otpInfo.set(null);
        this.otpModalOpen.set(false);
        this.emailBanner.set(null);
        this.step.set('confirm');
        this.savePending();
      },
      error: (err: unknown) => {
        this.lookingUp.set(false);
        this.errorMessage.set(problemDetail(err) ?? 'Could not check the recipient. Try again.');
      },
    });
  }

  protected openConfirmModal(): void {
    this.errorMessage.set(null);
    const existing = this.otpInfo();
    if (existing && existing.method !== 'NONE') {
      this.otpModalOpen.set(true);
      return;
    }
    this.requestOtp(true);
  }

  protected closeOtpModal(): void {
    this.otpModalOpen.set(false);
    this.emailBanner.set(null);
  }

  protected backToEdit(): void {
    this.errorMessage.set(null);
    this.otpModalOpen.set(false);
    this.emailBanner.set(null);
    this.transferSession.clear();
    this.step.set('form');
  }

  protected confirmTransfer(): void {
    if (this.form.invalid || !this.preview()) {
      return;
    }
    this.submitting.set(true);
    this.errorMessage.set(null);

    const { amount, note } = this.form.getRawValue();
    const input = toRecipientInput(this.recipient());
    // Reuse the current idempotency key on retries
    const otp = this.otp().trim();
    // Same idempotency key with or without the code: adding the code is a retry, not a new transfer.
    const challengeId = this.otpInfo()?.challengeId ?? null;
    const request = otp
      ? this.data.transfer(input, Number(amount), note, this.idempotencyKey(), otp, challengeId)
      : this.data.transfer(input, Number(amount), note, this.idempotencyKey());
    request.subscribe({
      next: (res) => {
        this.submitting.set(false);
        this.outcomeUnknown.set(false);
        this.otpModalOpen.set(false);
        this.emailBanner.set(null);
        this.transferSession.clear();
        // Renew key after a successful transfer
        this.renewIdempotencyKey();
        this.loadWallet();
        this.maybeSaveRecipient(res);
        void this.router.navigate(['/transfer/receipt', res.transferId]);
      },
      error: (err: unknown) => {
        this.submitting.set(false);
        if (isOutcomeUnknown(err)) {
          // Automatic retries already ran. Keep the same Idempotency-Key: pressing the button again either
          // returns the original transfer or performs it once, never twice.
          this.outcomeUnknown.set(true);
          this.errorMessage.set(OUTCOME_UNKNOWN_MESSAGE);
          return;
        }
        this.outcomeUnknown.set(false);
        const recovery = otpRecoveryFor(problemCode(err));
        if (recovery === 'reopen') {
          this.otpRequired.set(true);
          this.otpModalOpen.set(true);
          this.otp.set('');
        }
        if (recovery === 'resend') {
          // The old code is dead: send a fresh one automatically.
          this.requestOtp(true);
        }
        this.errorMessage.set(problemDetail(err) ?? 'Transfer failed. You can safely retry.');
      },
    });
  }

  protected needsCode(): boolean {
    return needsCode(this.otpInfo(), this.otpRequired());
  }

  protected requestOtp(openModalAfter = false): void {
    const { amount } = this.form.getRawValue();
    this.sendingOtp.set(true);
    this.mail.set(null);
    this.otp.set('');
    this.data.requestTransferOtp(toRecipientInput(this.recipient()), Number(amount)).subscribe({
      next: (info) => {
        this.sendingOtp.set(false);
        this.otpInfo.set(info);
        this.savePending();
        if (info.method === 'NONE') {
          // No OTP needed: submit directly
          this.confirmTransfer();
          return;
        }
        if (openModalAfter) {
          this.otpModalOpen.set(true);
        }
        if (info.method === 'EMAIL') {
          // Show the email in the floating banner above the modal
          this.onEmail(info.reference, (mail) => this.emailBanner.set(mail));
        }
      },
      error: (err: unknown) => {
        this.sendingOtp.set(false);
        this.errorMessage.set(problemDetail(err) ?? 'Could not send the one-time code.');
      },
    });
  }

  protected toggleMail(): void {
    if (this.mail()) {
      this.mail.set(null);
      return;
    }
    this.onEmail(this.otpInfo()?.reference, (mail) => this.mail.set(mail));
  }

  /** Emails arrive a moment after the request. Ignores one that comes when another code was requested since. */
  private onEmail(
    reference: string | null | undefined,
    use: (mail: MockEmailEntity) => void,
  ): void {
    if (!reference) {
      return;
    }
    waitForEmail(this.data, reference)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((mail) => {
        if (this.otpInfo()?.reference === reference) {
          use(mail);
        }
      });
  }

  protected useOtpCode(code: string): void {
    this.otp.set(code);
    this.emailBanner.set(null);
  }

  protected startNewTransfer(): void {
    this.transferSession.clear();
    this.otpModalOpen.set(false);
    this.emailBanner.set(null);
    this.preview.set(null);
    this.saveRecipient.set(false);
    this.nickname.set('');
    this.otpInfo.set(null);
    this.mail.set(null);
    this.otpRequired.set(false);
    this.otp.set('');
    this.step.set('form');
    this.recipient.set(EMPTY_RECIPIENT);
    this.form.reset({ amount: null, note: '' });
    this.renewIdempotencyKey();
  }

  private savePending(): void {
    const preview = this.preview();
    if (!preview || this.step() !== 'confirm') {
      return;
    }
    const { amount, note } = this.form.getRawValue();
    this.transferSession.save({
      recipient: this.recipient(),
      amount: Number(amount),
      note,
      preview,
      otpInfo: this.otpInfo(),
      otpRequired: this.otpRequired(),
      idempotencyKey: this.idempotencyKey(),
      saveRecipient: this.saveRecipient(),
      nickname: this.nickname(),
    });
  }

  private restorePending(): void {
    const pending = this.transferSession.get();
    if (!pending) {
      return;
    }
    this.recipient.set(pending.recipient);
    this.form.patchValue({ amount: pending.amount, note: pending.note }, { emitEvent: false });
    this.preview.set(pending.preview);
    this.otpInfo.set(pending.otpInfo);
    this.otpRequired.set(pending.otpRequired);
    this.idempotencyKey.set(pending.idempotencyKey);
    this.saveRecipient.set(pending.saveRecipient);
    this.nickname.set(pending.nickname);
    this.step.set('confirm');
    if (pending.otpInfo && pending.otpInfo.method !== 'NONE') {
      this.otpModalOpen.set(true);
    }
  }

  private maybeSaveRecipient(res: TransferResultEntity): void {
    if (!this.saveRecipient() || this.isSaved()) {
      return;
    }
    const nickname = this.nickname().trim() || res.recipientName;
    // Best effort: the transfer already succeeded and the page moves on to the receipt.
    this.data
      .save(toRecipientInput(this.recipient()), nickname)
      .subscribe({ error: () => undefined });
  }

  private renewIdempotencyKey(): void {
    this.idempotencyKey.set(this.data.generateIdempotencyKey('tx'));
  }

  private loadSaved(): void {
    this.data.listSaved().subscribe({ next: (list) => this.saved.set(list) });
  }

  private loadWallet(): void {
    this.walletFacade.load();
    this.data.getDailyLimit().subscribe({
      next: (limit) => this.dailyLimit.set(limit),
      error: () => this.dailyLimit.set(null),
    });
  }
}

function problemCode(err: unknown): string | null {
  return problemOf(err)?.code ?? null;
}

function problemDetail(err: unknown): string | null {
  return problemOf(err)?.detail ?? null;
}

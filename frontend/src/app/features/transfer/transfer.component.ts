import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
import { FormBuilder, Validators } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import {
  BankEntity,
  RecipientPreviewEntity,
  SavedRecipientEntity,
} from '../../domain/entities/recipient/recipient.entity';
import { DailyLimitEntity } from '../../domain/entities/wallet/wallet.entity';
import { TransferResultEntity } from '../../domain/entities/transfer/transfer.entity';
import { UserProfileEntity } from '../../domain/entities/account/account.entity';
import { TransferFacade } from './data-access/transfer.facade';
import {
  EMPTY_RECIPIENT,
  RecipientDraft,
  toRecipientInput,
  validateRecipient,
} from '../../shared/recipient/recipient-draft';
import { BankTransfersComponent } from './bank-transfers.component';
import { ScheduledTransfersComponent } from './scheduled-transfers.component';
import { TransferOtpState } from './data-access/transfer-otp-state';
import { TransferSessionService } from './data-access/transfer-session.service';
import { isOutcomeUnknown, problemOf } from '../../core/errors/http-error';
import { ThbCurrencyPipe } from '../../shared/money/thb-currency.pipe';
import { WalletFacade } from '../../core/state/wallet';
import { OtpEmailBannerComponent } from './ui/otp-email-banner.component';
import { TransferConfirmComponent } from './ui/transfer-confirm.component';
import { TransferFormComponent } from './ui/transfer-form.component';
import { TransferOtpModalComponent } from './ui/transfer-otp-modal.component';
import { SkeletonComponent } from '../../shared/ui/skeleton.component';
import { OUTCOME_UNKNOWN_MESSAGE, isSavedRecipient, otpRecoveryFor } from './domain/transfer-rules';

@Component({
  selector: 'app-transfer',
  imports: [
    ThbCurrencyPipe,
    BankTransfersComponent,
    ScheduledTransfersComponent,
    TransferFormComponent,
    TransferConfirmComponent,
    OtpEmailBannerComponent,
    TransferOtpModalComponent,
    SkeletonComponent,
  ],
  providers: [TransferOtpState],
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
          [sendingOtp]="otp.sending()"
          [submitting]="submitting()"
          [(saveRecipient)]="saveRecipient"
          [(nickname)]="nickname"
          (back)="backToEdit()"
          (confirmRequested)="openConfirmModal()"
        />
      } @else {
        <!-- Step 1: Transfer Form -->
        <app-transfer-form
          class="block"
          [form]="form"
          [banks]="banks()"
          [saved]="saved()"
          [recipient]="recipient()"
          [errorMessage]="errorMessage()"
          [lookingUp]="lookingUp()"
          (recipientChange)="onRecipientChange($event)"
          (submitted)="proceedToConfirm()"
        />

        <app-bank-transfers class="block" />
        <app-scheduled-transfers class="block" />
      }
    </div>

    <!-- Simulated Push Email Notification Banner (above the OTP modal so user never has to close the modal) -->
    @if (otp.banner(); as banner) {
      <app-otp-email-banner
        [banner]="banner"
        (dismissed)="otp.dismissBanner()"
        (codeUsed)="otp.use($event)"
      />
    }

    <!-- OTP Verification Modal -->
    @if (otp.windowOpen()) {
      <app-transfer-otp-modal
        [otpInfo]="otp.info()"
        [errorMessage]="errorMessage()"
        [submitting]="submitting()"
        [sendingOtp]="otp.sending()"
        [mail]="otp.mail()"
        [needsCode]="otp.needsCode()"
        [outcomeUnknown]="outcomeUnknown()"
        [(otp)]="otp.code"
        (closed)="otp.close()"
        (mailToggled)="otp.toggleMail()"
        (resendRequested)="requestOtp()"
        (codeUsed)="otp.use($event)"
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
  protected readonly otp = inject(TransferOtpState);

  private readonly walletFacade = inject(WalletFacade);
  protected readonly wallet = this.walletFacade.wallet;
  protected readonly loadingWallet = computed(
    () => this.walletFacade.loading() && this.wallet() === null,
  );
  protected readonly senderProfile = signal<UserProfileEntity | null>(null);
  protected readonly dailyLimit = signal<DailyLimitEntity | null>(null);
  protected readonly banks = signal<readonly BankEntity[]>([]);
  protected readonly saved = signal<readonly SavedRecipientEntity[]>([]);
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

  // Exposed for unit testing idempotency-key lifecycle
  readonly idempotencyKey = signal<string>('');

  protected readonly form = this.fb.group({
    amount: [null as number | null, [Validators.required, Validators.min(0.01)]],
    note: this.fb.nonNullable.control('', [Validators.maxLength(255)]),
  });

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
        this.otp.forget();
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
    if (!this.otp.reopen()) {
      this.requestOtp();
    }
  }

  protected backToEdit(): void {
    this.errorMessage.set(null);
    this.otp.close();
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
    const code = this.otp.code().trim();
    // Same idempotency key with or without the code: adding the code is a retry, not a new transfer.
    const challengeId = this.otp.info()?.challengeId ?? null;
    const request = code
      ? this.data.transfer(input, Number(amount), note, this.idempotencyKey(), code, challengeId)
      : this.data.transfer(input, Number(amount), note, this.idempotencyKey());
    request.subscribe({
      next: (res) => {
        this.submitting.set(false);
        this.outcomeUnknown.set(false);
        this.otp.close();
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
          this.otp.askAgain();
        }
        if (recovery === 'resend') {
          // The old code is dead: send a fresh one automatically.
          this.requestOtp();
        }
        this.errorMessage.set(problemDetail(err) ?? 'Transfer failed. You can safely retry.');
      },
    });
  }

  protected requestOtp(): void {
    const amount = Number(this.form.getRawValue().amount);
    this.otp.request(toRecipientInput(this.recipient()), amount).subscribe({
      next: (info) => {
        this.savePending();
        if (info.method === 'NONE') {
          // No code needed: submit directly
          this.confirmTransfer();
        }
      },
      error: (err: unknown) => {
        this.errorMessage.set(problemDetail(err) ?? 'Could not send the one-time code.');
      },
    });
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
      otpInfo: this.otp.info(),
      otpRequired: this.otp.required(),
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
    this.otp.restore(pending.otpInfo, pending.otpRequired);
    this.idempotencyKey.set(pending.idempotencyKey);
    this.saveRecipient.set(pending.saveRecipient);
    this.nickname.set(pending.nickname);
    this.step.set('confirm');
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

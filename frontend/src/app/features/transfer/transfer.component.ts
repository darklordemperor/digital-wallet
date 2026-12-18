import { DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import {
  Bank,
  DailyLimit,
  MockEmail,
  ProblemDetail,
  RecipientPreview,
  SavedRecipient,
  TransferOtpRequest,
  TransferResponse,
  UserProfile,
  WalletSummary,
} from '../../core/models/wallet.models';
import { AccountApiService } from '../../core/services/account-api.service';
import { RecipientApiService, recipientIcon } from '../../core/services/recipient-api.service';
import { WalletApiService } from '../../core/services/wallet-api.service';
import {
  EMPTY_RECIPIENT,
  RecipientDraft,
  formatRecipientValue,
  toRecipientInput,
  validateRecipient,
} from '../../shared/recipient/recipient-draft';
import { RecipientFieldsComponent } from '../../shared/recipient/recipient-fields.component';
import { ScheduledTransfersComponent } from './scheduled-transfers.component';
import { TransferSessionService } from './transfer-session.service';

@Component({
  selector: 'app-transfer',
  imports: [
    ReactiveFormsModule,
    DecimalPipe,
    RouterLink,
    ScheduledTransfersComponent,
    RecipientFieldsComponent,
  ],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="max-w-2xl mx-auto space-y-6">
      <div>
        <h1 class="text-2xl font-bold text-slate-900">Transfer Money</h1>
        <p class="text-sm text-slate-600">
          Send THB to a bank account. Review the recipient's details before confirming.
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
      @if (dailyLimit(); as limit) {
        <p class="text-xs text-slate-600 -mt-3 px-1" data-testid="daily-limit">
          Daily limit: {{ limit.remainingToday | number: '1.2-2' }} of
          {{ limit.dailyLimit | number: '1.2-2' }} THB left today
        </p>
      }

      @if (step() === 'confirm' && preview(); as p) {
        <!-- Step 2: Confirm Transfer Details (Profile + Bank Account, then Confirm -> OTP Modal) -->
        <section
          class="bg-white rounded-2xl border border-slate-200 shadow-sm p-6 sm:p-8 space-y-5"
        >
          <div class="space-y-2">
            <button
              type="button"
              (click)="backToEdit()"
              [disabled]="submitting()"
              class="inline-flex items-center gap-1.5 px-2.5 py-1.5 -ml-2.5 rounded-lg text-sm font-medium text-slate-600 hover:text-slate-900 hover:bg-slate-100 transition-colors cursor-pointer disabled:opacity-50"
            >
              <svg
                viewBox="0 0 24 24"
                class="h-4 w-4"
                fill="none"
                stroke="currentColor"
                stroke-width="2.2"
                aria-hidden="true"
              >
                <path
                  stroke-linecap="round"
                  stroke-linejoin="round"
                  d="M15.75 19.5 8.25 12l7.5-7.5"
                />
              </svg>
              <span>Back</span>
            </button>
            <div>
              <h2 class="text-lg font-bold text-slate-900">Confirm Transfer Details</h2>
              <p class="text-sm text-slate-600">
                Verify sender, recipient, and amount before confirming.
              </p>
            </div>
          </div>

          @if (errorMessage(); as error) {
            <div
              role="alert"
              class="rounded-xl bg-red-50 border border-red-200 px-4 py-3 text-sm text-red-700"
            >
              {{ error }}
            </div>
          }

          <!-- From -> To Profile & Bank Cards -->
          <div class="space-y-2.5">
            <!-- Sender -->
            <div
              class="flex items-center gap-3.5 rounded-xl border border-slate-200 bg-slate-50/70 p-4"
            >
              @if (senderProfile()?.avatarUrl; as senderAvatar) {
                <img
                  [src]="senderAvatar"
                  alt="Your profile"
                  class="h-11 w-11 rounded-full object-cover border border-slate-200 shrink-0"
                />
              } @else {
                <div
                  class="h-11 w-11 rounded-full bg-wallet-hero text-white font-bold text-sm flex items-center justify-center shrink-0"
                  aria-hidden="true"
                >
                  {{ initials(senderProfile()?.fullName ?? wallet()?.fullName ?? 'U') }}
                </div>
              }
              <div class="min-w-0">
                <p class="text-[11px] font-semibold uppercase tracking-wider text-slate-500">
                  From
                </p>
                <p class="font-semibold text-slate-900 truncate">
                  {{ senderProfile()?.fullName ?? wallet()?.fullName ?? 'My Wallet' }}
                </p>
                @if (senderProfile()?.nickname; as nick) {
                  <p class="text-xs text-slate-500 truncate">{{ nick }} &bull; Digital Wallet</p>
                } @else {
                  <p class="text-xs text-slate-500">Digital Wallet (THB)</p>
                }
              </div>
            </div>

            <div class="flex justify-center text-slate-400" aria-hidden="true">
              <svg
                viewBox="0 0 24 24"
                class="h-5 w-5"
                fill="none"
                stroke="currentColor"
                stroke-width="2"
              >
                <path stroke-linecap="round" stroke-linejoin="round" d="M12 5v14m0 0-5-5m5 5 5-5" />
              </svg>
            </div>

            <!-- Recipient -->
            <div
              class="flex items-center gap-3.5 rounded-xl border border-blue-200 bg-sky-50/40 p-4"
            >
              <div class="relative shrink-0">
                @if (p.avatarUrl) {
                  <img
                    [src]="p.avatarUrl"
                    alt="Recipient profile"
                    class="h-11 w-11 rounded-full object-cover border border-slate-200"
                  />
                } @else {
                  <div
                    class="h-11 w-11 rounded-full bg-slate-700 text-white font-bold text-sm flex items-center justify-center"
                    aria-hidden="true"
                  >
                    {{ initials(p.maskedName) }}
                  </div>
                }
                <img
                  [src]="icon(p.type, p.bankCode)"
                  alt=""
                  width="20"
                  height="20"
                  class="h-5 w-5 rounded-full ring-2 ring-white absolute -bottom-1 -right-1 bg-white"
                />
              </div>
              <div class="min-w-0">
                <p class="text-[11px] font-semibold uppercase tracking-wider text-blue-700">To</p>
                <p class="font-semibold text-slate-900 truncate" data-testid="recipient-name">
                  {{ p.maskedName }}
                </p>
                <p class="text-sm text-slate-600 font-money truncate">
                  {{ bankName(p.bankCode) }} {{ p.maskedValue }}
                </p>
              </div>
            </div>
          </div>

          <dl class="bg-slate-50 rounded-xl p-4 space-y-3 text-sm">
            <div class="flex justify-between gap-4">
              <dt class="text-slate-600">Amount</dt>
              <dd class="font-money text-base font-bold text-slate-900">
                {{ form.controls.amount.value | number: '1.2-2' }} THB
              </dd>
            </div>
            <div class="flex justify-between gap-4">
              <dt class="text-slate-600">Fee</dt>
              <dd class="font-money text-slate-900">0.00 THB</dd>
            </div>
            @if (form.controls.note.value.trim()) {
              <div class="flex justify-between gap-4">
                <dt class="text-slate-600">Note</dt>
                <dd class="text-slate-900 text-right">{{ form.controls.note.value.trim() }}</dd>
              </div>
            }
          </dl>

          @if (!isSaved()) {
            <div class="space-y-2">
              <label class="flex items-center gap-2 text-sm text-slate-700 cursor-pointer">
                <input
                  type="checkbox"
                  [checked]="saveRecipient()"
                  (change)="saveRecipient.set($any($event.target).checked)"
                />
                Save this recipient
              </label>
              @if (saveRecipient()) {
                <label for="tx-nickname" class="sr-only">Nickname</label>
                <input
                  id="tx-nickname"
                  type="text"
                  maxlength="60"
                  placeholder="Nickname, e.g. Mom"
                  [value]="nickname()"
                  (input)="nickname.set($any($event.target).value)"
                  class="w-full rounded-xl border border-slate-300 px-3.5 py-2 text-sm"
                />
              }
            </div>
          }

          <button
            type="button"
            (click)="openConfirmModal()"
            [disabled]="sendingOtp() || submitting()"
            class="w-full btn-wallet-primary rounded-xl py-3 px-4 text-sm font-semibold min-h-12 cursor-pointer disabled:opacity-50"
          >
            {{ sendingOtp() ? 'Sending OTP…' : 'Confirm' }}
          </button>
        </section>
      } @else {
        <!-- Step 1: Transfer Form -->
        <section
          class="bg-white rounded-2xl border border-slate-200 shadow-sm p-6 sm:p-8 space-y-5"
        >
          @if (savedBankRecipients().length > 0) {
            <div>
              <p class="text-sm font-medium text-slate-700 mb-2">Saved recipients</p>
              <ul class="flex flex-wrap gap-2">
                @for (s of savedBankRecipients(); track s.id) {
                  <li>
                    <button
                      type="button"
                      (click)="useSaved(s)"
                      class="flex items-center gap-2 rounded-full border border-slate-300 bg-white pl-1 pr-3 py-1 text-sm hover:bg-slate-50 cursor-pointer"
                    >
                      <img [src]="icon(s.type, s.bankCode)" alt="" class="h-6 w-6" />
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
              <label for="tx-amount" class="block text-sm font-medium text-slate-700 mb-1.5">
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
              [disabled]="lookingUp()"
              class="w-full btn-wallet-primary rounded-xl py-3 px-4 text-sm font-semibold min-h-12 cursor-pointer"
            >
              {{ lookingUp() ? 'Checking recipient…' : 'Review Transfer' }}
            </button>
          </form>
        </section>

        <app-scheduled-transfers />
      }
    </div>

    <!-- Simulated Push Email Notification Banner (above the OTP modal so user never has to close the modal) -->
    @if (emailBanner(); as banner) {
      <div
        role="status"
        aria-live="polite"
        data-testid="otp-email-banner"
        class="fixed top-4 right-4 z-60 max-w-sm w-[calc(100%-2rem)] rounded-2xl bg-slate-900 text-white shadow-2xl border border-slate-700 p-4 space-y-2"
      >
        <div class="flex items-start justify-between gap-2">
          <div class="min-w-0">
            <p class="text-[11px] font-semibold uppercase tracking-wider text-sky-300">
              Mock Email Received
            </p>
            <p class="text-sm font-semibold truncate mt-0.5">{{ banner.subject }}</p>
          </div>
          <button
            type="button"
            (click)="emailBanner.set(null)"
            aria-label="Dismiss email banner"
            class="text-slate-400 hover:text-white text-xs px-1 cursor-pointer"
          >
            ✕
          </button>
        </div>
        @if (extractOtpCode(banner.body); as bannerCode) {
          <div class="flex items-center justify-between gap-3 rounded-xl bg-slate-800 px-3 py-2">
            <div>
              <p class="text-[11px] text-slate-400">One-time code</p>
              <p class="font-money text-lg font-bold tracking-widest text-sky-300">
                {{ bannerCode }}
              </p>
            </div>
            <button
              type="button"
              (click)="useOtpCode(bannerCode)"
              class="px-3 py-1.5 rounded-lg bg-sky-500 hover:bg-sky-400 text-slate-950 text-xs font-bold cursor-pointer"
            >
              Fill code
            </button>
          </div>
        }
      </div>
    }

    <!-- OTP Verification Modal -->
    @if (otpModalOpen()) {
      <div
        class="fixed inset-0 z-50 bg-slate-900/50 backdrop-blur-xs flex items-center justify-center p-4"
        role="dialog"
        aria-modal="true"
        aria-labelledby="otp-modal-title"
      >
        <div
          class="w-full max-w-md bg-white rounded-2xl border border-slate-200 shadow-2xl p-6 space-y-4"
          data-testid="otp-box"
        >
          <div class="flex items-start justify-between gap-3">
            <div>
              <h3 id="otp-modal-title" class="text-lg font-bold text-slate-900">Verify Transfer</h3>
              @if (otpInfo()?.method === 'EMAIL') {
                <p class="text-xs text-slate-600 mt-0.5">
                  We sent a 6-digit code to
                  <span class="font-semibold text-slate-900">{{ otpInfo()!.maskedEmail }}</span>
                  (ref <span class="font-mono font-semibold">{{ otpInfo()!.reference }}</span>).
                </p>
              } @else {
                <p class="text-xs text-slate-600 mt-0.5">
                  Enter the 6-digit code from your authenticator app.
                </p>
              }
            </div>
            <button
              type="button"
              (click)="closeOtpModal()"
              [disabled]="submitting()"
              aria-label="Close verification modal"
              class="h-8 w-8 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100 flex items-center justify-center cursor-pointer"
            >
              ✕
            </button>
          </div>

          @if (errorMessage(); as error) {
            <div
              role="alert"
              class="rounded-xl bg-red-50 border border-red-200 px-3.5 py-2.5 text-xs text-red-700"
            >
              {{ error }}
            </div>
          }

          <div>
            <label for="tx-otp" class="block text-sm font-medium text-slate-700 mb-1.5">{{
              otpInfo()?.method === 'EMAIL'
                ? 'One-time code from your email'
                : 'Code from your authenticator app'
            }}</label>
            <input
              id="tx-otp"
              inputmode="numeric"
              autocomplete="one-time-code"
              maxlength="16"
              placeholder="000000"
              [value]="otp()"
              (input)="otp.set($any($event.target).value)"
              class="font-money w-full rounded-xl border border-slate-300 px-4 py-2.5 text-center text-lg tracking-[0.35em] bg-white focus:outline-none focus:ring-2 focus:ring-blue-500"
            />
          </div>

          @if (otpInfo()?.method === 'EMAIL') {
            <div class="flex flex-wrap items-center justify-between gap-2 text-xs">
              <div class="flex items-center gap-2">
                <button
                  type="button"
                  (click)="toggleMail()"
                  class="px-3 py-1.5 rounded-lg bg-amber-50 border border-amber-200 font-medium text-amber-900 hover:bg-amber-100/70 transition-colors cursor-pointer"
                >
                  {{ mail() ? 'Hide mock email' : 'View mock email' }}
                </button>
                <button
                  type="button"
                  (click)="requestOtp(true)"
                  [disabled]="sendingOtp()"
                  class="font-medium text-blue-700 hover:underline cursor-pointer disabled:opacity-50"
                >
                  {{ sendingOtp() ? 'Sending…' : 'Resend code' }}
                </button>
              </div>
              <a routerLink="/mailbox" class="font-medium text-slate-500 hover:text-blue-700">
                Open mailbox
              </a>
            </div>

            @if (mail(); as m) {
              <div
                class="rounded-xl border border-slate-200 bg-slate-50 p-3 text-xs text-slate-700 space-y-1.5"
                data-testid="mock-email"
              >
                <div class="flex items-start justify-between gap-2">
                  <div>
                    <p class="font-semibold text-slate-900">{{ m.subject }}</p>
                    <p class="text-slate-500">To: {{ m.to }} (simulated)</p>
                  </div>
                  @if (extractOtpCode(m.body); as extractedCode) {
                    <button
                      type="button"
                      (click)="useOtpCode(extractedCode)"
                      class="shrink-0 px-2.5 py-1 rounded-md bg-sky-50 border border-sky-200 font-semibold text-blue-700 hover:bg-sky-100 cursor-pointer"
                    >
                      Use {{ extractedCode }}
                    </button>
                  }
                </div>
                <p class="whitespace-pre-line">{{ m.body }}</p>
              </div>
            }
          }

          <button
            type="button"
            (click)="confirmTransfer()"
            [disabled]="submitting() || (needsCode() && !otp().trim())"
            class="w-full btn-wallet-primary rounded-xl py-3 px-4 text-sm font-semibold min-h-12 cursor-pointer disabled:opacity-50"
          >
            {{ submitting() ? 'Sending...' : 'Confirm & Send' }}
          </button>
        </div>
      </div>
    }
  `,
})
export class TransferComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly api = inject(WalletApiService);
  private readonly accountApi = inject(AccountApiService, { optional: true });
  private readonly recipients = inject(RecipientApiService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly transferSession = inject(TransferSessionService);

  protected readonly wallet = signal<WalletSummary | null>(null);
  protected readonly senderProfile = signal<UserProfile | null>(null);
  protected readonly dailyLimit = signal<DailyLimit | null>(null);
  protected readonly banks = signal<Bank[]>([]);
  protected readonly saved = signal<SavedRecipient[]>([]);
  // PromptPay chips hidden while PromptPay QR flow is commented out.
  protected readonly savedBankRecipients = computed(() =>
    this.saved().filter((s) => s.type === 'BANK_ACCOUNT'),
  );
  protected readonly recipient = signal<RecipientDraft>(EMPTY_RECIPIENT);
  protected readonly preview = signal<RecipientPreview | null>(null);
  protected readonly step = signal<'form' | 'confirm'>('form');
  protected readonly lookingUp = signal(false);
  protected readonly submitting = signal(false);
  protected readonly errorMessage = signal<string | null>(null);
  protected readonly saveRecipient = signal(false);
  protected readonly nickname = signal('');
  protected readonly otpRequired = signal(false);
  protected readonly otpInfo = signal<TransferOtpRequest | null>(null);
  protected readonly otpModalOpen = signal(false);
  protected readonly sendingOtp = signal(false);
  protected readonly mail = signal<MockEmail | null>(null);
  protected readonly emailBanner = signal<MockEmail | null>(null);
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
    this.accountApi?.getProfile().subscribe({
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
    this.recipients.banks().subscribe({ next: (banks) => this.banks.set(banks) });
    this.loadSaved();
  }

  /** Opened from a dashboard favorite: fill recipient, amount and note; a code is still required. */
  private prefillFromFavorite(id: string): void {
    this.api.listFavorites().subscribe({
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

  protected useSaved(s: SavedRecipient): void {
    const limit =
      s.type === 'PROMPTPAY_PHONE'
        ? 10
        : Math.max(...(this.banks().find((b) => b.code === s.bankCode)?.accountLengths ?? [10]));
    const formatted = formatRecipientValue(s.type, s.bankCode, s.value, limit);
    this.onRecipientChange({ type: s.type, bankCode: s.bankCode, value: formatted });
  }

  protected isSaved(): boolean {
    const input = toRecipientInput(this.recipient());
    return this.saved().some(
      (s) =>
        s.type === input.type &&
        (s.bankCode ?? null) === (input.bankCode ?? null) &&
        s.value === input.value,
    );
  }

  protected bankName(code: string | null): string {
    return code ? (this.banks().find((b) => b.code === code)?.shortName ?? code) : 'PromptPay';
  }

  protected initials(name: string): string {
    const parts = name
      .trim()
      .split(/\s+/)
      .filter((p) => p.length > 0);
    if (parts.length === 0) {
      return 'U';
    }
    if (parts.length === 1) {
      return parts[0].charAt(0).toUpperCase();
    }
    return (parts[0].charAt(0) + parts[1].charAt(0)).toUpperCase();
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
    this.recipients.lookup(toRecipientInput(this.recipient())).subscribe({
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
      ? this.api.transfer(input, Number(amount), note, this.idempotencyKey(), otp, challengeId)
      : this.api.transfer(input, Number(amount), note, this.idempotencyKey());
    request.subscribe({
      next: (res) => {
        this.submitting.set(false);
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
        const code = problemCode(err);
        if (code === 'MFA_REQUIRED' || code === 'MFA_INVALID' || code === 'OTP_REQUIRED') {
          this.otpRequired.set(true);
          this.otpModalOpen.set(true);
          this.otp.set('');
        }
        if (code === 'OTP_EXPIRED') {
          // The old code is dead: send a fresh one automatically.
          this.requestOtp(true);
        }
        this.errorMessage.set(problemDetail(err) ?? 'Transfer failed. You can safely retry.');
      },
    });
  }

  /** A code is needed unless the server said NONE (per-transfer codes switched off and below step-up). */
  protected needsCode(): boolean {
    const method = this.otpInfo()?.method;
    return this.otpRequired() || method === 'EMAIL' || method === 'TOTP';
  }

  protected requestOtp(openModalAfter = false): void {
    const { amount } = this.form.getRawValue();
    this.sendingOtp.set(true);
    this.mail.set(null);
    this.otp.set('');
    this.api.requestTransferOtp(toRecipientInput(this.recipient()), Number(amount)).subscribe({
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
          // Fetch latest mock email for the floating notification banner above the modal
          this.api.mockMailbox(1).subscribe({
            next: (mails) => {
              if (mails[0]) {
                this.emailBanner.set(mails[0]);
              }
            },
            error: () => undefined,
          });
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
    this.api.mockMailbox(1).subscribe({ next: (mails) => this.mail.set(mails[0] ?? null) });
  }

  protected extractOtpCode(body: string): string | null {
    return /one-time code is (\d{6})/.exec(body)?.[1] ?? null;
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

  private maybeSaveRecipient(res: TransferResponse): void {
    if (!this.saveRecipient() || this.isSaved()) {
      return;
    }
    const nickname = this.nickname().trim() || res.recipientName;
    // Best effort: the transfer already succeeded and the page moves on to the receipt.
    this.recipients
      .save(toRecipientInput(this.recipient()), nickname)
      .subscribe({ error: () => undefined });
  }

  private renewIdempotencyKey(): void {
    this.idempotencyKey.set(this.api.generateIdempotencyKey('tx'));
  }

  private loadSaved(): void {
    this.recipients.listSaved().subscribe({ next: (list) => this.saved.set(list) });
  }

  private loadWallet(): void {
    this.api.getMyWallet().subscribe({
      next: (w) => this.wallet.set(w),
    });
    this.api.getDailyLimit().subscribe({
      next: (limit) => this.dailyLimit.set(limit),
      error: () => this.dailyLimit.set(null),
    });
  }
}

function problemCode(err: unknown): string | null {
  return err instanceof HttpErrorResponse
    ? ((err.error as ProblemDetail | null)?.code ?? null)
    : null;
}

function problemDetail(err: unknown): string | null {
  return err instanceof HttpErrorResponse
    ? ((err.error as ProblemDetail | null)?.detail ?? null)
    : null;
}

import { DestroyRef, Injectable, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Observable, tap } from 'rxjs';
import { MockEmailEntity } from '../../../domain/entities/mailbox/mock-email.entity';
import { RecipientInput } from '../../../domain/entities/recipient/recipient.entity';
import { TransferOtpEntity } from '../../../domain/entities/transfer/transfer.entity';
import { waitForEmail } from '../../../shared/mock-email/wait-for-email';
import { needsCode } from '../domain/transfer-rules';
import { TransferFacade } from './transfer.facade';

/**
 * The one-time code of the transfer on screen: the request, the window that asks for it and the email
 * that brings it. TransferComponent provides it and decides when money is sent.
 */
@Injectable()
export class TransferOtpState {
  private readonly data = inject(TransferFacade);
  private readonly destroyRef = inject(DestroyRef);

  private readonly infoSignal = signal<TransferOtpEntity | null>(null);
  private readonly requiredSignal = signal(false);
  private readonly windowOpenSignal = signal(false);
  private readonly sendingSignal = signal(false);
  private readonly mailSignal = signal<MockEmailEntity | null>(null);
  private readonly bannerSignal = signal<MockEmailEntity | null>(null);

  readonly code = signal('');
  readonly info = this.infoSignal.asReadonly();
  /** The server refused an attempt because the code was missing or wrong. */
  readonly required = this.requiredSignal.asReadonly();
  readonly windowOpen = this.windowOpenSignal.asReadonly();
  readonly sending = this.sendingSignal.asReadonly();
  /** The email inside the window. */
  readonly mail = this.mailSignal.asReadonly();
  /** The email as a notification above the window. */
  readonly banner = this.bannerSignal.asReadonly();
  readonly needsCode = computed(() => needsCode(this.info(), this.required()));

  /** Requests a new code. Unless none is needed, the window opens when the answer arrives. */
  request(recipient: RecipientInput, amount: number): Observable<TransferOtpEntity> {
    this.sendingSignal.set(true);
    this.mailSignal.set(null);
    this.code.set('');
    return this.data.requestTransferOtp(recipient, amount).pipe(
      tap({
        next: (info) => {
          this.sendingSignal.set(false);
          this.infoSignal.set(info);
          if (info.method !== 'NONE') {
            this.windowOpenSignal.set(true);
          }
          if (info.method === 'EMAIL') {
            this.onEmail(info.reference, (mail) => this.bannerSignal.set(mail));
          }
        },
        error: () => this.sendingSignal.set(false),
      }),
    );
  }

  /** Opens the window for a code that was sent before. False when there is none. */
  reopen(): boolean {
    const info = this.info();
    if (!info || info.method === 'NONE') {
      return false;
    }
    this.windowOpenSignal.set(true);
    return true;
  }

  /** The server refused the attempt: asks for the code again. */
  askAgain(): void {
    this.requiredSignal.set(true);
    this.windowOpenSignal.set(true);
    this.code.set('');
  }

  close(): void {
    this.windowOpenSignal.set(false);
    this.dismissBanner();
  }

  /** Another transfer is being reviewed: the last code does not belong to it. */
  forget(): void {
    this.infoSignal.set(null);
    this.close();
  }

  restore(info: TransferOtpEntity | null, required: boolean): void {
    this.infoSignal.set(info);
    this.requiredSignal.set(required);
    this.reopen();
  }

  use(code: string): void {
    this.code.set(code);
    this.dismissBanner();
  }

  dismissBanner(): void {
    this.bannerSignal.set(null);
  }

  toggleMail(): void {
    if (this.mail()) {
      this.mailSignal.set(null);
      return;
    }
    this.onEmail(this.info()?.reference, (mail) => this.mailSignal.set(mail));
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
        if (this.info()?.reference === reference) {
          use(mail);
        }
      });
  }
}

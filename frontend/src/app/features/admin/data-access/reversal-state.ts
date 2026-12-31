import { Injectable, inject, signal } from '@angular/core';
import { problemOf } from '../../../core/errors/http-error';
import { AdminFacade } from './admin.facade';

/** The same transfer can be on screen in both lists; the form opens only in the one that was used. */
export type ReversalList = 'transactions' | 'audit-log';

interface PendingReversal {
  transferId: string;
  openedFrom: ReversalList;
}

/**
 * The one reversal that can be open in the back office. AdminComponent provides it, and the
 * transactions and the audit log share it.
 */
@Injectable()
export class ReversalState {
  private readonly data = inject(AdminFacade);
  private readonly pending = signal<PendingReversal | null>(null);
  private readonly savingSignal = signal(false);
  private readonly errorSignal = signal<string | null>(null);
  private idempotencyKey = '';

  readonly reason = signal('');
  readonly saving = this.savingSignal.asReadonly();
  readonly error = this.errorSignal.asReadonly();

  /** The transfer whose form is open in this list, if any. */
  targetIn(list: ReversalList): string | null {
    const pending = this.pending();
    return pending?.openedFrom === list ? pending.transferId : null;
  }

  start(transferId: string, openedFrom: ReversalList): void {
    this.pending.set({ transferId, openedFrom });
    this.reason.set('');
    this.errorSignal.set(null);
    // One key per reversal attempt, reused on retry, so a double submit cannot reverse twice.
    this.idempotencyKey = `rev-${crypto.randomUUID()}`;
  }

  cancel(): void {
    this.pending.set(null);
  }

  confirm(onReversed: () => void): void {
    const transferId = this.pending()?.transferId;
    if (!transferId || !this.reason().trim()) {
      return;
    }
    this.savingSignal.set(true);
    this.errorSignal.set(null);
    this.data.reverseTransfer(transferId, this.reason(), this.idempotencyKey).subscribe({
      next: () => {
        this.savingSignal.set(false);
        this.pending.set(null);
        onReversed();
      },
      error: (err: unknown) => {
        this.errorSignal.set(problemOf(err)?.detail ?? 'Could not reverse the transfer.');
        this.savingSignal.set(false);
      },
    });
  }
}

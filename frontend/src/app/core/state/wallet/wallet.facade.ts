import { Injectable, inject } from '@angular/core';
import { Store } from '@ngrx/store';
import { WalletActions } from './wallet.actions';
import { selectWallet, selectWalletError, selectWalletLoading } from './wallet.reducer';

/**
 * The only thing components use: signals to read, intent methods to write. Components never see actions,
 * so the store can change shape without touching templates.
 */
@Injectable({ providedIn: 'root' })
export class WalletFacade {
  private readonly store = inject(Store);

  readonly wallet = this.store.selectSignal(selectWallet);
  readonly loading = this.store.selectSignal(selectWalletLoading);
  readonly error = this.store.selectSignal(selectWalletError);

  load(): void {
    this.store.dispatch(WalletActions.loadRequested());
  }

  /** After a transfer or top-up committed: show the server's new balance. */
  moneyMoved(): void {
    this.store.dispatch(WalletActions.moneyMoved());
  }
}

import { Action } from '@ngrx/store';

type Masked = Record<string, unknown>;

/** DevTools must not keep emails, names or balances in its history. */
function maskWallet(wallet: Masked | null | undefined): Masked | null {
  return wallet ? { ...wallet, email: '***', fullName: '***', balance: '***' } : null;
}

export function maskWalletState(state: unknown): unknown {
  const s = state as { wallet?: { wallet?: Masked | null } } | null;
  if (!s?.wallet) {
    return state;
  }
  return { ...s, wallet: { ...s.wallet, wallet: maskWallet(s.wallet.wallet) } };
}

export function maskWalletAction(action: Action): Action {
  const a = action as Action & { wallet?: Masked };
  return a.wallet ? ({ ...a, wallet: maskWallet(a.wallet) } as Action) : action;
}

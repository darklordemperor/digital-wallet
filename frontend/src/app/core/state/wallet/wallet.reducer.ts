import { createFeature, createReducer, on } from '@ngrx/store';
import { WalletEntity } from '../../../domain/entities/wallet/wallet.entity';
import { SessionActions } from '../../session/session.actions';
import { WalletActions } from './wallet.actions';

export interface WalletState {
  /** Owner of everything below; answers for any other user are ignored. */
  userId: string | null;
  wallet: WalletEntity | null;
  loading: boolean;
  error: string | null;
}

export const initialWalletState: WalletState = {
  userId: null,
  wallet: null,
  loading: false,
  error: null,
};

export const walletFeature = createFeature({
  name: 'wallet',
  reducer: createReducer(
    initialWalletState,
    on(SessionActions.userChanged, (state, { userId }) =>
      userId === state.userId ? state : { ...initialWalletState, userId },
    ),
    on(WalletActions.loadRequested, WalletActions.moneyMoved, (state) => ({
      ...state,
      loading: true,
      error: null,
    })),
    on(WalletActions.loadSucceeded, (state, { wallet, userId }) =>
      userId !== state.userId ? state : { ...state, wallet, loading: false, error: null },
    ),
    on(WalletActions.loadFailed, (state, { error, userId }) =>
      userId !== state.userId ? state : { ...state, loading: false, error },
    ),
  ),
});

export const {
  selectWallet,
  selectLoading: selectWalletLoading,
  selectError: selectWalletError,
} = walletFeature;

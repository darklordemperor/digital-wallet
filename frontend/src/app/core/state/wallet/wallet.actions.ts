import { createActionGroup, emptyProps, props } from '@ngrx/store';
import { WalletEntity } from '../../../domain/entities/wallet/wallet.entity';

/** Events about the signed-in user's wallet. userId ties each answer to the account that asked. */
export const WalletActions = createActionGroup({
  source: 'Wallet',
  events: {
    'Load Requested': emptyProps(),
    /** A transfer / top-up / reversal committed: reload the balance from the server (never computed here). */
    'Money Moved': emptyProps(),
    'Load Succeeded': props<{ wallet: WalletEntity; userId: string }>(),
    'Load Failed': props<{ error: string; userId: string }>(),
  },
});

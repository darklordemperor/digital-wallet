/**
 * Compile-time contract check between the hand-written models in `wallet.models.ts` and the types generated
 * from the backend OpenAPI snapshot (`docs/openapi.json` -> `api-schema.d.ts`) and from the notification service's
 * (`docs/openapi-notification.json` -> `api-notification-schema.d.ts`).
 *
 * Checked by `npm run api:check` (tsc with tsconfig.contract.json). A frontend property that the backend
 * no longer sends, or whose primitive kind changed (string / number / boolean / array / object), fails the build.
 * Refresh the generated types after an intended API change with `npm run api:generate`.
 */
import type { components as NotificationComponents } from './api-notification-schema';
import type { components } from './api-schema';
import type * as M from './wallet.models';

type Schemas = components['schemas'];
type NotificationSchemas = NotificationComponents['schemas'];

type Kind<T> = T extends string
  ? 'string'
  : T extends number
    ? 'number'
    : T extends boolean
      ? 'boolean'
      : T extends readonly unknown[]
        ? 'array'
        : 'object';

type MissingKeys<Frontend, Backend> = Exclude<keyof Frontend, keyof Backend>;

type KindMismatches<Frontend, Backend> = {
  [K in keyof Frontend & keyof Backend]: Kind<NonNullable<Frontend[K]>> extends Kind<
    NonNullable<Backend[K]>
  >
    ? never
    : K;
}[keyof Frontend & keyof Backend];

/** `true` when compatible; otherwise an object naming the offending properties (shown in the tsc error). */
type Compatible<Frontend, Backend> = [MissingKeys<Frontend, Backend>] extends [never]
  ? [KindMismatches<Frontend, Backend>] extends [never]
    ? true
    : { kindMismatch: KindMismatches<Frontend, Backend> }
  : { missingInBackend: MissingKeys<Frontend, Backend> };

type Assert<T extends true> = T;

export type ApiContractChecks = [
  Assert<Compatible<M.UserSummary, Schemas['UserSummary']>>,
  Assert<Compatible<M.AuthResponse, Schemas['AuthResponse']>>,
  Assert<Compatible<M.RefreshResponse, Schemas['RefreshResponse']>>,
  Assert<Compatible<M.WalletSummary, Schemas['WalletMeResponse']>>,
  Assert<Compatible<M.TopupResponse, Schemas['TopupResponse']>>,
  Assert<Compatible<M.TransferResponse, Schemas['TransferResponse']>>,
  Assert<Compatible<M.TransactionItem, Schemas['TransactionItemResponse']>>,
  Assert<Compatible<M.TransactionPage, Schemas['TransactionPageResponse']>>,
  Assert<Compatible<M.TransactionFeed, Schemas['TransactionFeedResponse']>>,
  Assert<Compatible<M.DailySummaryItem, Schemas['DailySummaryItem']>>,
  Assert<Compatible<M.DailySummaryResponse, Schemas['DailySummaryResponse']>>,
  Assert<Compatible<M.AppNotification, NotificationSchemas['NotificationResponse']>>,
  Assert<Compatible<M.AdminWallet, Schemas['AdminWalletResponse']>>,
  Assert<Compatible<M.WalletStatusResponse, Schemas['WalletStatusResponse']>>,
  Assert<Compatible<M.AuditLogEntry, Schemas['AuditLogResponse']>>,
  Assert<Compatible<M.ScheduledTransfer, Schemas['ScheduledTransferResponse']>>,
  Assert<Compatible<M.DailyLimit, Schemas['DailyLimitResponse']>>,
  Assert<Compatible<M.ReconciliationReport, Schemas['ReconciliationReport']>>,
  Assert<Compatible<M.Bank, Schemas['Bank']>>,
  Assert<Compatible<M.RecipientPreview, Schemas['RecipientPreview']>>,
  Assert<Compatible<M.SavedRecipient, Schemas['SavedRecipientResponse']>>,
  Assert<Compatible<M.PaymentAlias, Schemas['AliasResponse']>>,
  Assert<Compatible<M.MockEmail, NotificationSchemas['MailResponse']>>,
  Assert<Compatible<M.TransferReceipt, Schemas['Receipt']>>,
  Assert<Compatible<M.FavoriteTransfer, Schemas['FavoriteResponse']>>,
  Assert<Compatible<M.UserProfile, Schemas['UserProfile']>>,
  Assert<Compatible<M.SignedInDevice, Schemas['Session']>>,
  Assert<Compatible<M.SavedCard, Schemas['SavedCard']>>,
  Assert<Compatible<M.CardTopupIntentView, Schemas['IntentView']>>,
  Assert<Compatible<M.AdminTransaction, Schemas['AdminTransactionView']>>,
  Assert<Compatible<M.WebhookDelivery, Schemas['WebhookDelivery']>>,
  Assert<Compatible<M.RiskAlert, Schemas['RiskAlert']>>,
  Assert<Compatible<M.ProblemDetail, Schemas['ProblemDetail']>>,
];

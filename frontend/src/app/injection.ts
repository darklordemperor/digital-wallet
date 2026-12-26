import { EnvironmentProviders, Provider, makeEnvironmentProviders } from '@angular/core';
import { IdempotencyKeyProviderImpl } from './data/repositories/idempotency-key.provider.impl';
import { WalletRepositoryImpl } from './data/repositories/wallet.repository.impl';
import { TransferRepositoryImpl } from './data/repositories/transfer.repository.impl';
import { RecipientRepositoryImpl } from './data/repositories/recipient.repository.impl';
import { CardTopupRepositoryImpl } from './data/repositories/card-topup.repository.impl';
import { BankTransferRepositoryImpl } from './data/repositories/bank-transfer.repository.impl';
import { ScheduledTransferRepositoryImpl } from './data/repositories/scheduled-transfer.repository.impl';
import { MailboxRepositoryImpl } from './data/repositories/mailbox.repository.impl';
import { AccountRepositoryImpl } from './data/repositories/account.repository.impl';
import { NotificationRepositoryImpl } from './data/repositories/notification.repository.impl';
import { WalletRepository } from './domain/repositories/wallet.repository';
import { TransferRepository } from './domain/repositories/transfer.repository';
import { RecipientRepository } from './domain/repositories/recipient.repository';
import { CardTopupRepository } from './domain/repositories/card-topup.repository';
import { BankTransferRepository } from './domain/repositories/bank-transfer.repository';
import { CreateBankTransferUseCase } from './domain/usecases/bank-transfer/create-bank-transfer.use-case';
import { ListBankTransfersUseCase } from './domain/usecases/bank-transfer/list-bank-transfers.use-case';
import { RequestBankTransferOtpUseCase } from './domain/usecases/bank-transfer/request-bank-transfer-otp.use-case';
import { ScheduledTransferRepository } from './domain/repositories/scheduled-transfer.repository';
import { MailboxRepository } from './domain/repositories/mailbox.repository';
import { AccountRepository } from './domain/repositories/account.repository';
import { NotificationRepository } from './domain/repositories/notification.repository';
import { IdempotencyKeyProvider } from './domain/shared/idempotency-key.provider';
import { TopUpWalletUseCase } from './domain/usecases/wallet/top-up-wallet.use-case';
import { ViewDailyLimitUseCase } from './domain/usecases/wallet/view-daily-limit.use-case';
import { ViewDailySummaryUseCase } from './domain/usecases/wallet/view-daily-summary.use-case';
import { ViewRecentTransactionsUseCase } from './domain/usecases/wallet/view-recent-transactions.use-case';
import { ViewWalletUseCase } from './domain/usecases/wallet/view-wallet.use-case';
import { DownloadMonthlyStatementUseCase } from './domain/usecases/history/download-monthly-statement.use-case';
import { ExportTransactionsCsvUseCase } from './domain/usecases/history/export-transactions-csv.use-case';
import { ViewTransactionFeedUseCase } from './domain/usecases/history/view-transaction-feed.use-case';
import { AddFavoriteTransferUseCase } from './domain/usecases/transfer/add-favorite-transfer.use-case';
import { DeleteFavoriteTransferUseCase } from './domain/usecases/transfer/delete-favorite-transfer.use-case';
import { ListFavoriteTransfersUseCase } from './domain/usecases/transfer/list-favorite-transfers.use-case';
import { RequestTransferOtpUseCase } from './domain/usecases/transfer/request-transfer-otp.use-case';
import { SendTransferUseCase } from './domain/usecases/transfer/send-transfer.use-case';
import { ViewTransferReceiptUseCase } from './domain/usecases/transfer/view-transfer-receipt.use-case';
import { LinkPaymentAliasUseCase } from './domain/usecases/recipient/link-payment-alias.use-case';
import { ListBanksUseCase } from './domain/usecases/recipient/list-banks.use-case';
import { ListPaymentAliasesUseCase } from './domain/usecases/recipient/list-payment-aliases.use-case';
import { ListSavedRecipientsUseCase } from './domain/usecases/recipient/list-saved-recipients.use-case';
import { LookUpRecipientUseCase } from './domain/usecases/recipient/look-up-recipient.use-case';
import { SaveRecipientUseCase } from './domain/usecases/recipient/save-recipient.use-case';
import { SearchSavedRecipientsUseCase } from './domain/usecases/recipient/search-saved-recipients.use-case';
import { UnlinkPaymentAliasUseCase } from './domain/usecases/recipient/unlink-payment-alias.use-case';
import { DeleteSavedCardUseCase } from './domain/usecases/card-topup/delete-saved-card.use-case';
import { ListSavedCardsUseCase } from './domain/usecases/card-topup/list-saved-cards.use-case';
import { StartCardTopupUseCase } from './domain/usecases/card-topup/start-card-topup.use-case';
import { VerifyCardTopup3dsUseCase } from './domain/usecases/card-topup/verify-card-topup3ds.use-case';
import { CancelScheduledTransferUseCase } from './domain/usecases/scheduled-transfer/cancel-scheduled-transfer.use-case';
import { CreateScheduledTransferUseCase } from './domain/usecases/scheduled-transfer/create-scheduled-transfer.use-case';
import { ListScheduledTransfersUseCase } from './domain/usecases/scheduled-transfer/list-scheduled-transfers.use-case';
import { PauseScheduledTransferUseCase } from './domain/usecases/scheduled-transfer/pause-scheduled-transfer.use-case';
import { ResumeScheduledTransferUseCase } from './domain/usecases/scheduled-transfer/resume-scheduled-transfer.use-case';
import { ListMockEmailsUseCase } from './domain/usecases/mailbox/list-mock-emails.use-case';
import { ChangePasswordUseCase } from './domain/usecases/account/change-password.use-case';
import { DisableMfaUseCase } from './domain/usecases/account/disable-mfa.use-case';
import { EnableMfaUseCase } from './domain/usecases/account/enable-mfa.use-case';
import { StartMfaSetupUseCase } from './domain/usecases/account/start-mfa-setup.use-case';
import { UpdateProfileUseCase } from './domain/usecases/account/update-profile.use-case';
import { EndSessionUseCase } from './domain/usecases/account/end-session.use-case';
import { AddPasskeyUseCase } from './domain/usecases/account/add-passkey.use-case';
import { ListPasskeysUseCase } from './domain/usecases/account/list-passkeys.use-case';
import { RemovePasskeyUseCase } from './domain/usecases/account/remove-passkey.use-case';
import { ListSessionsUseCase } from './domain/usecases/account/list-sessions.use-case';
import { SendEmailVerificationUseCase } from './domain/usecases/account/send-email-verification.use-case';
import { ViewMfaStatusUseCase } from './domain/usecases/account/view-mfa-status.use-case';
import { ViewProfileUseCase } from './domain/usecases/account/view-profile.use-case';
import { CountUnreadNotificationsUseCase } from './domain/usecases/notification/count-unread-notifications.use-case';
import { ListNotificationsUseCase } from './domain/usecases/notification/list-notifications.use-case';
import { MarkAllNotificationsReadUseCase } from './domain/usecases/notification/mark-all-notifications-read.use-case';
import { MarkNotificationReadUseCase } from './domain/usecases/notification/mark-notification-read.use-case';

/**
 * Composition root of the domain and data layers, like `injection.dart` in the AIS Flutter modules:
 * binds every repository interface (domain) to its implementation (data) and registers every use case.
 * Use cases are plain classes (no Angular decorators), so they are built here with `useFactory`.
 *
 * Registered in app.config.ts and, for unit tests, in src/test-providers.ts.
 */
export function provideDomain(): EnvironmentProviders {
  // The admin area is registered by its lazy route instead (injection.admin.ts), so it stays out of the
  // initial bundle.
  return makeEnvironmentProviders([...repositories(), ...useCases()]);
}

/** Domain repository (abstract class, also the DI token) -> data implementation. */
function repositories(): Provider[] {
  return [
    { provide: WalletRepository, useClass: WalletRepositoryImpl },
    { provide: TransferRepository, useClass: TransferRepositoryImpl },
    { provide: RecipientRepository, useClass: RecipientRepositoryImpl },
    { provide: CardTopupRepository, useClass: CardTopupRepositoryImpl },
    { provide: BankTransferRepository, useClass: BankTransferRepositoryImpl },
    { provide: ScheduledTransferRepository, useClass: ScheduledTransferRepositoryImpl },
    { provide: MailboxRepository, useClass: MailboxRepositoryImpl },
    { provide: AccountRepository, useClass: AccountRepositoryImpl },
    { provide: NotificationRepository, useClass: NotificationRepositoryImpl },
    { provide: IdempotencyKeyProvider, useClass: IdempotencyKeyProviderImpl },
  ];
}

function useCases(): Provider[] {
  return [
    // wallet
    useCase(TopUpWalletUseCase, WalletRepository),
    useCase(ViewDailyLimitUseCase, WalletRepository),
    useCase(ViewDailySummaryUseCase, WalletRepository),
    useCase(ViewRecentTransactionsUseCase, WalletRepository),
    useCase(ViewWalletUseCase, WalletRepository),
    // history
    useCase(DownloadMonthlyStatementUseCase, WalletRepository),
    useCase(ExportTransactionsCsvUseCase, WalletRepository),
    useCase(ViewTransactionFeedUseCase, WalletRepository),
    // transfer
    useCase(AddFavoriteTransferUseCase, TransferRepository),
    useCase(DeleteFavoriteTransferUseCase, TransferRepository),
    useCase(ListFavoriteTransfersUseCase, TransferRepository),
    useCase(RequestTransferOtpUseCase, TransferRepository),
    useCase(SendTransferUseCase, TransferRepository),
    useCase(ViewTransferReceiptUseCase, TransferRepository),
    // recipient
    useCase(LinkPaymentAliasUseCase, RecipientRepository),
    useCase(ListBanksUseCase, RecipientRepository),
    useCase(ListPaymentAliasesUseCase, RecipientRepository),
    useCase(ListSavedRecipientsUseCase, RecipientRepository),
    useCase(LookUpRecipientUseCase, RecipientRepository),
    useCase(SaveRecipientUseCase, RecipientRepository),
    useCase(SearchSavedRecipientsUseCase, RecipientRepository),
    useCase(UnlinkPaymentAliasUseCase, RecipientRepository),
    // card-topup
    useCase(DeleteSavedCardUseCase, CardTopupRepository),
    useCase(ListSavedCardsUseCase, CardTopupRepository),
    useCase(StartCardTopupUseCase, CardTopupRepository),
    useCase(VerifyCardTopup3dsUseCase, CardTopupRepository),
    // bank-transfer
    useCase(CreateBankTransferUseCase, BankTransferRepository),
    useCase(ListBankTransfersUseCase, BankTransferRepository),
    useCase(RequestBankTransferOtpUseCase, BankTransferRepository),
    // scheduled-transfer
    useCase(CancelScheduledTransferUseCase, ScheduledTransferRepository),
    useCase(CreateScheduledTransferUseCase, ScheduledTransferRepository),
    useCase(ListScheduledTransfersUseCase, ScheduledTransferRepository),
    useCase(PauseScheduledTransferUseCase, ScheduledTransferRepository),
    useCase(ResumeScheduledTransferUseCase, ScheduledTransferRepository),
    // mailbox
    useCase(ListMockEmailsUseCase, MailboxRepository),
    // account
    useCase(ChangePasswordUseCase, AccountRepository),
    useCase(DisableMfaUseCase, AccountRepository),
    useCase(EnableMfaUseCase, AccountRepository),
    useCase(StartMfaSetupUseCase, AccountRepository),
    useCase(UpdateProfileUseCase, AccountRepository),
    useCase(ViewMfaStatusUseCase, AccountRepository),
    useCase(ListPasskeysUseCase, AccountRepository),
    useCase(AddPasskeyUseCase, AccountRepository),
    useCase(RemovePasskeyUseCase, AccountRepository),
    useCase(ListSessionsUseCase, AccountRepository),
    useCase(SendEmailVerificationUseCase, AccountRepository),
    useCase(EndSessionUseCase, AccountRepository),
    useCase(ViewProfileUseCase, AccountRepository),
    // notification
    useCase(CountUnreadNotificationsUseCase, NotificationRepository),
    useCase(ListNotificationsUseCase, NotificationRepository),
    useCase(MarkAllNotificationsReadUseCase, NotificationRepository),
    useCase(MarkNotificationReadUseCase, NotificationRepository),
  ];
}

/** `{ provide: UseCase, useFactory: (repo) => new UseCase(repo), deps: [Repository] }`. */
export function useCase<TUseCase, TRepository>(
  type: new (repository: TRepository) => TUseCase,
  repository: abstract new (...args: never[]) => TRepository,
): Provider {
  return { provide: type, useFactory: (repo: TRepository) => new type(repo), deps: [repository] };
}

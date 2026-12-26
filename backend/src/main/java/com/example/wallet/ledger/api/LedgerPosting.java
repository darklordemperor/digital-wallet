package com.example.wallet.ledger.api;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

/**
 * The only way for another module to move money. Each posting changes the balance and writes the matching ledger
 * entries together, so a caller cannot do one without the other.
 *
 * <p>Postings join the caller's transaction and fail without one. Pass wallets returned by a {@code lock} method of
 * {@link WalletAccounts} in the same transaction and not posted to since: the new balance is computed from them.
 * The caller checks wallet status and funds first, because the error differs per operation.
 */
public interface LedgerPosting {

    /** Credits a top-up and returns the wallet with its new balance. */
    Wallet postTopup(Wallet wallet, BigDecimal amount, UUID topupId);

    /** Moves a transfer: a debit on {@code from} and a credit on {@code to}. */
    Posted postTransfer(Wallet from, Wallet to, BigDecimal amount, UUID transferId);

    /** Moves money back for a reversal: {@code from} is the original recipient, {@code to} the original sender. */
    Posted postReversal(Wallet from, Wallet to, BigDecimal amount, UUID reversalId);

    /** Debits money that goes to another bank and returns the wallet with its new balance. */
    Wallet postBankOut(Wallet wallet, BigDecimal amount, UUID bankTransferId);

    /** Credits money that another bank did not take. */
    Wallet postBankRefund(Wallet wallet, BigDecimal amount, UUID bankTransferId);

    /** The wallet's balance right after that top-up, for idempotent replays. */
    Optional<BigDecimal> findBalanceAfterTopup(UUID topupId, UUID walletId);

    /** The wallet's balance right after that transfer, for idempotent replays. */
    Optional<BigDecimal> findBalanceAfterTransfer(UUID transferId, UUID walletId);

    /** Both wallets with their new balances. */
    record Posted(Wallet from, Wallet to) {}
}

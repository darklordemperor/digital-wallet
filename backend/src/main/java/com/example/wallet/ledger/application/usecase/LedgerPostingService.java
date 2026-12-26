package com.example.wallet.ledger.application.usecase;

import com.example.wallet.ledger.api.LedgerPosting;
import com.example.wallet.ledger.api.Wallet;
import com.example.wallet.ledger.application.port.out.LedgerEntryRepository;
import com.example.wallet.ledger.application.port.out.WalletRepository;
import com.example.wallet.ledger.domain.model.LedgerEntry;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** MANDATORY: a posting without the caller's transaction would release the wallet locks too early. */
@Service
public class LedgerPostingService implements LedgerPosting {

    private static final String TOPUP = "TOPUP";
    private static final String TRANSFER = "TRANSFER";
    private static final String REVERSAL = "REVERSAL";
    private static final String BANK_OUT = "BANK_OUT";
    private static final String BANK_REFUND = "BANK_REFUND";

    private final WalletRepository walletRepository;
    private final LedgerEntryRepository ledgerEntryRepository;

    public LedgerPostingService(WalletRepository walletRepository, LedgerEntryRepository ledgerEntryRepository) {
        this.walletRepository = walletRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Wallet postTopup(Wallet wallet, BigDecimal amount, UUID topupId) {
        return credit(wallet, amount, TOPUP, topupId);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Wallet postBankOut(Wallet wallet, BigDecimal amount, UUID bankTransferId) {
        Wallet updated =
                walletRepository.updateBalance(wallet.id(), wallet.balance().subtract(amount));
        ledgerEntryRepository.insert(
                wallet.id(), null, BANK_OUT, "DEBIT", amount, updated.balance(), BANK_OUT, bankTransferId);
        return updated;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Wallet postBankRefund(Wallet wallet, BigDecimal amount, UUID bankTransferId) {
        return credit(wallet, amount, BANK_REFUND, bankTransferId);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Posted postTransfer(Wallet from, Wallet to, BigDecimal amount, UUID transferId) {
        return move(from, to, amount, TRANSFER, transferId);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public Posted postReversal(Wallet from, Wallet to, BigDecimal amount, UUID reversalId) {
        return move(from, to, amount, REVERSAL, reversalId);
    }

    @Override
    public Optional<BigDecimal> findBalanceAfterTopup(UUID topupId, UUID walletId) {
        return findBalanceAfter(TOPUP, topupId, walletId);
    }

    @Override
    public Optional<BigDecimal> findBalanceAfterTransfer(UUID transferId, UUID walletId) {
        return findBalanceAfter(TRANSFER, transferId, walletId);
    }

    /** Money from outside: there is no other wallet, and the entry type is the reference type. */
    private Wallet credit(Wallet wallet, BigDecimal amount, String type, UUID referenceId) {
        Wallet updated =
                walletRepository.updateBalance(wallet.id(), wallet.balance().add(amount));
        ledgerEntryRepository.insert(wallet.id(), null, type, "CREDIT", amount, updated.balance(), type, referenceId);
        return updated;
    }

    /** The entry types are the reference type plus {@code _OUT} and {@code _IN}. */
    private Posted move(Wallet from, Wallet to, BigDecimal amount, String referenceType, UUID referenceId) {
        Wallet updatedFrom =
                walletRepository.updateBalance(from.id(), from.balance().subtract(amount));
        Wallet updatedTo = walletRepository.updateBalance(to.id(), to.balance().add(amount));
        ledgerEntryRepository.insert(
                from.id(),
                to.id(),
                referenceType + "_OUT",
                "DEBIT",
                amount,
                updatedFrom.balance(),
                referenceType,
                referenceId);
        ledgerEntryRepository.insert(
                to.id(),
                from.id(),
                referenceType + "_IN",
                "CREDIT",
                amount,
                updatedTo.balance(),
                referenceType,
                referenceId);
        return new Posted(updatedFrom, updatedTo);
    }

    private Optional<BigDecimal> findBalanceAfter(String referenceType, UUID referenceId, UUID walletId) {
        return ledgerEntryRepository
                .findByReferenceAndWalletId(referenceType, referenceId, walletId)
                .map(LedgerEntry::balanceAfter);
    }
}

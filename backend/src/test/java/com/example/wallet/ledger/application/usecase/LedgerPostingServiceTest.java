package com.example.wallet.ledger.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import com.example.wallet.ledger.api.LedgerPosting.Posted;
import com.example.wallet.ledger.api.Wallet;
import com.example.wallet.ledger.application.port.out.LedgerEntryRepository;
import com.example.wallet.ledger.application.port.out.WalletRepository;
import com.example.wallet.ledger.domain.model.LedgerEntry;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

class LedgerPostingServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-22T03:00:00Z");
    private static final UUID FROM = UUID.randomUUID();
    private static final UUID TO = UUID.randomUUID();
    private static final UUID REFERENCE = UUID.randomUUID();
    private static final BigDecimal AMOUNT = new BigDecimal("30.00");

    private final WalletRepository wallets = mock(WalletRepository.class);
    private final LedgerEntryRepository entries = mock(LedgerEntryRepository.class);
    private final LedgerPostingService service = new LedgerPostingService(wallets, entries);

    @BeforeEach
    void setUp() {
        given(wallets.updateBalance(any(), any()))
                .willAnswer(inv -> wallet(
                        inv.getArgument(0), inv.<BigDecimal>getArgument(1).toPlainString()));
    }

    @Test
    void topupShouldCreditTheWalletAndWriteOneEntry() {
        Wallet updated = service.postTopup(wallet(TO, "5.00"), AMOUNT, REFERENCE);

        assertThat(updated.balance()).isEqualByComparingTo("35.00");
        InOrder order = inOrder(wallets, entries);
        order.verify(wallets).updateBalance(TO, new BigDecimal("35.00"));
        order.verify(entries).insert(TO, null, "TOPUP", "CREDIT", AMOUNT, new BigDecimal("35.00"), "TOPUP", REFERENCE);
        verifyNoMoreInteractions(wallets, entries);
    }

    @Test
    void transferShouldDebitTheSenderAndCreditTheRecipient() {
        Posted posted = service.postTransfer(wallet(FROM, "100.00"), wallet(TO, "5.00"), AMOUNT, REFERENCE);

        assertMoved(posted, "TRANSFER");
    }

    @Test
    void reversalShouldUseItsOwnEntryTypes() {
        Posted posted = service.postReversal(wallet(FROM, "100.00"), wallet(TO, "5.00"), AMOUNT, REFERENCE);

        assertMoved(posted, "REVERSAL");
    }

    @Test
    void balanceAfterShouldComeFromTheMatchingEntry() {
        given(entries.findByReferenceAndWalletId("TOPUP", REFERENCE, TO)).willReturn(Optional.of(entry("35.00")));
        given(entries.findByReferenceAndWalletId("TRANSFER", REFERENCE, TO)).willReturn(Optional.of(entry("70.00")));

        assertThat(service.findBalanceAfterTopup(REFERENCE, TO)).contains(new BigDecimal("35.00"));
        assertThat(service.findBalanceAfterTransfer(REFERENCE, TO)).contains(new BigDecimal("70.00"));
        assertThat(service.findBalanceAfterTransfer(REFERENCE, FROM)).isEmpty();
    }

    private void assertMoved(Posted posted, String type) {
        BigDecimal fromAfter = new BigDecimal("70.00");
        BigDecimal toAfter = new BigDecimal("35.00");
        assertThat(posted.from().balance()).isEqualByComparingTo(fromAfter);
        assertThat(posted.to().balance()).isEqualByComparingTo(toAfter);
        InOrder order = inOrder(wallets, entries);
        order.verify(wallets).updateBalance(FROM, fromAfter);
        order.verify(wallets).updateBalance(TO, toAfter);
        order.verify(entries).insert(FROM, TO, type + "_OUT", "DEBIT", AMOUNT, fromAfter, type, REFERENCE);
        order.verify(entries).insert(TO, FROM, type + "_IN", "CREDIT", AMOUNT, toAfter, type, REFERENCE);
        verifyNoMoreInteractions(wallets, entries);
    }

    private static Wallet wallet(UUID id, String balance) {
        return new Wallet(id, UUID.randomUUID(), new BigDecimal(balance), "THB", "ACTIVE", NOW, NOW);
    }

    private static LedgerEntry entry(String balanceAfter) {
        return new LedgerEntry(
                UUID.randomUUID(),
                TO,
                null,
                "ANY",
                "CREDIT",
                AMOUNT,
                new BigDecimal(balanceAfter),
                "ANY",
                REFERENCE,
                NOW);
    }
}

package com.example.wallet.ledger.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

import com.example.wallet.ledger.api.TransactionItem;
import com.example.wallet.ledger.api.TransferNotes;
import com.example.wallet.ledger.api.TransferNotes.TransferNote;
import com.example.wallet.ledger.api.WalletOwners;
import com.example.wallet.ledger.api.WalletOwners.WalletOwner;
import com.example.wallet.ledger.domain.model.HistoryEntry;
import com.example.wallet.ledger.domain.model.LedgerEntry;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TransactionDescriberTest {

    private static final UUID BOB = UUID.randomUUID();
    private static final UUID TRANSFER = UUID.randomUUID();

    private final WalletOwners owners = mock(WalletOwners.class);
    private final TransferNotes notes = mock(TransferNotes.class);
    private final TransactionDescriber describer = new TransactionDescriber(owners, List.of(notes));

    @BeforeEach
    void setUp() {
        given(notes.referenceTypes()).willReturn(Set.of("TRANSFER"));
    }

    @Test
    void transferAddressedByEmailShowsTheEmailToBothSides() {
        given(owners.findOwners(Set.of(BOB))).willReturn(Map.of(BOB, new WalletOwner("bob@example.com", "Bob")));
        given(notes.findNotes(Set.of(TRANSFER))).willReturn(Map.of(TRANSFER, new TransferNote("Dinner", null)));

        List<TransactionItem> items = describer.describe(
                List.of(entry("DEBIT", "TRANSFER", TRANSFER, BOB), entry("CREDIT", "TRANSFER", TRANSFER, BOB)));

        assertThat(items).extracting(TransactionItem::counterpartyEmail).containsOnly("bob@example.com");
        assertThat(items).extracting(TransactionItem::note).containsOnly("Dinner");
    }

    @Test
    void transferAddressedByAliasHidesTheEmailFromBothSides() {
        given(owners.findOwners(Set.of(BOB))).willReturn(Map.of(BOB, new WalletOwner("bob@example.com", "Bob")));
        given(notes.findNotes(Set.of(TRANSFER)))
                .willReturn(Map.of(TRANSFER, new TransferNote(null, "KBANK xxx-x-x4567-x")));

        List<TransactionItem> items = describer.describe(
                List.of(entry("DEBIT", "TRANSFER", TRANSFER, BOB), entry("CREDIT", "TRANSFER", TRANSFER, BOB)));

        assertThat(items).extracting(TransactionItem::counterpartyEmail).containsExactly("KBANK xxx-x-x4567-x", "Bob");
    }

    @Test
    void reversalShowsTheEmailAndHasNoNote() {
        given(owners.findOwners(Set.of(BOB))).willReturn(Map.of(BOB, new WalletOwner("bob@example.com", "Bob")));

        TransactionItem item = describer
                .describe(List.of(entry("CREDIT", "REVERSAL", UUID.randomUUID(), BOB)))
                .getFirst();

        assertThat(item.counterpartyEmail()).isEqualTo("bob@example.com");
        assertThat(item.note()).isNull();
        then(notes).should(never()).findNotes(any());
    }

    @Test
    void topupNeedsNoLookup() {
        TransactionItem item = describer
                .describe(List.of(entry("CREDIT", "TOPUP", UUID.randomUUID(), null)))
                .getFirst();

        assertThat(item.counterpartyEmail()).isNull();
        assertThat(item.note()).isNull();
        then(owners).shouldHaveNoInteractions();
        then(notes).should(never()).findNotes(any());
    }

    private static HistoryEntry entry(String direction, String referenceType, UUID referenceId, UUID counterparty) {
        return new HistoryEntry(
                new LedgerEntry(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        referenceType + "_X",
                        direction,
                        BigDecimal.TEN,
                        BigDecimal.TEN,
                        referenceType,
                        referenceId,
                        Instant.EPOCH),
                counterparty);
    }
}

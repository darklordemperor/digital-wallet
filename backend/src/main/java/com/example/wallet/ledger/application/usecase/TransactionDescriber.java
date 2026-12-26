package com.example.wallet.ledger.application.usecase;

import com.example.wallet.ledger.api.TransactionItem;
import com.example.wallet.ledger.api.TransferNotes;
import com.example.wallet.ledger.api.TransferNotes.TransferNote;
import com.example.wallet.ledger.api.WalletOwners;
import com.example.wallet.ledger.api.WalletOwners.WalletOwner;
import com.example.wallet.ledger.domain.model.HistoryEntry;
import com.example.wallet.ledger.domain.model.LedgerEntry;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Adds the counterparty and the note to ledger entries, with one lookup of each per batch. */
@Component
public class TransactionDescriber {

    private static final TransferNote NO_NOTE = new TransferNote(null, null);

    private final WalletOwners walletOwners;
    private final List<TransferNotes> transferNotes;

    public TransactionDescriber(WalletOwners walletOwners, List<TransferNotes> transferNotes) {
        this.walletOwners = walletOwners;
        this.transferNotes = List.copyOf(transferNotes);
    }

    public List<TransactionItem> describe(List<HistoryEntry> entries) {
        Set<UUID> userIds = entries.stream()
                .map(HistoryEntry::counterpartyUserId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<UUID, WalletOwner> owners = userIds.isEmpty() ? Map.of() : walletOwners.findOwners(userIds);
        // Ids are unique across all kinds of transfers (UUIDs), so one map is enough.
        Map<UUID, TransferNote> notes = new HashMap<>();
        for (TransferNotes source : transferNotes) {
            Set<UUID> ids = entries.stream()
                    .map(HistoryEntry::entry)
                    .filter(entry -> source.referenceTypes().contains(entry.referenceType()))
                    .map(LedgerEntry::referenceId)
                    .collect(Collectors.toSet());
            if (!ids.isEmpty()) {
                notes.putAll(source.findNotes(ids));
            }
        }
        return entries.stream().map(row -> describe(row, owners, notes)).toList();
    }

    private static TransactionItem describe(
            HistoryEntry row, Map<UUID, WalletOwner> owners, Map<UUID, TransferNote> notes) {
        LedgerEntry entry = row.entry();
        WalletOwner owner = row.counterpartyUserId() == null ? null : owners.get(row.counterpartyUserId());
        TransferNote note = notes.getOrDefault(entry.referenceId(), NO_NOTE);
        return new TransactionItem(
                entry.id(),
                entry.entryType(),
                entry.direction(),
                entry.amount(),
                entry.balanceAfter(),
                counterparty(entry.direction(), owner, note.recipientDisplay()),
                entry.referenceId(),
                note.note(),
                entry.createdAt());
    }

    /**
     * Paid by alias: the sender sees the masked alias, the recipient sees the sender's name; neither learns the other's
     * email. Transfers addressed by email keep showing the email.
     */
    private static String counterparty(String direction, WalletOwner owner, String recipientDisplay) {
        if (recipientDisplay != null && "DEBIT".equals(direction)) {
            return recipientDisplay;
        }
        if (owner == null) {
            // Money that another bank sent back.
            return recipientDisplay;
        }
        return recipientDisplay == null ? owner.email() : owner.fullName();
    }
}

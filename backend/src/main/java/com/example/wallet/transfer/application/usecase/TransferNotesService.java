package com.example.wallet.transfer.application.usecase;

import com.example.wallet.ledger.api.TransferNotes;
import com.example.wallet.transfer.application.port.out.TransferRepository;
import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Gives the ledger history the note of each transfer. */
@Service
public class TransferNotesService implements TransferNotes {

    private final TransferRepository transferRepository;

    public TransferNotesService(TransferRepository transferRepository) {
        this.transferRepository = transferRepository;
    }

    @Override
    public Set<String> referenceTypes() {
        return Set.of("TRANSFER");
    }

    @Override
    public Map<UUID, TransferNote> findNotes(Collection<UUID> transferIds) {
        return transferRepository.findNotes(transferIds);
    }
}

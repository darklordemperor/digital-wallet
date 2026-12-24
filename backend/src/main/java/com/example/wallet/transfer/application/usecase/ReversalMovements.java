package com.example.wallet.transfer.application.usecase;

import com.example.wallet.ledger.api.MovementSource;
import com.example.wallet.transfer.application.port.out.TransferReversalRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Tells the ledger which reversals it should have recorded. */
@Component
@Order(2)
public class ReversalMovements implements MovementSource {

    private final TransferReversalRepository reversalRepository;

    public ReversalMovements(TransferReversalRepository reversalRepository) {
        this.reversalRepository = reversalRepository;
    }

    @Override
    public String checkName() {
        return "REVERSAL_PAIRS";
    }

    @Override
    public String description() {
        return "Each reversal has exactly one REVERSAL_OUT on the original recipient and one REVERSAL_IN"
                + " on the original sender, and only reversed transfers are marked REVERSED";
    }

    @Override
    public String referenceType() {
        return "REVERSAL";
    }

    @Override
    public List<Movement> findAfter(UUID afterId, int limit) {
        return reversalRepository.findMovementsAfter(afterId, limit);
    }

    @Override
    public long countOwnViolations() {
        return reversalRepository.countStatusMismatches();
    }
}

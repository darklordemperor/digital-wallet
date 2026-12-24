package com.example.wallet.transfer.application.usecase;

import com.example.wallet.ledger.api.MovementSource;
import com.example.wallet.transfer.application.port.out.TransferRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Tells the ledger which transfers it should have recorded. */
@Component
@Order(1)
public class TransferMovements implements MovementSource {

    private final TransferRepository transferRepository;

    public TransferMovements(TransferRepository transferRepository) {
        this.transferRepository = transferRepository;
    }

    @Override
    public String checkName() {
        return "TRANSFER_PAIRS";
    }

    @Override
    public String description() {
        return "Each transfer has exactly one TRANSFER_OUT on the sender and one TRANSFER_IN on the"
                + " recipient for the transfer amount";
    }

    @Override
    public String referenceType() {
        return "TRANSFER";
    }

    @Override
    public List<Movement> findAfter(UUID afterId, int limit) {
        return transferRepository.findMovementsAfter(afterId, limit);
    }
}

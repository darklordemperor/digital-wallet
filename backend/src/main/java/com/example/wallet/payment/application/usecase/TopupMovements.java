package com.example.wallet.payment.application.usecase;

import com.example.wallet.ledger.api.MovementSource;
import com.example.wallet.payment.application.port.out.TopupRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Tells the ledger which top-ups it should have recorded. */
@Component
@Order(3)
public class TopupMovements implements MovementSource {

    private final TopupRepository topupRepository;

    public TopupMovements(TopupRepository topupRepository) {
        this.topupRepository = topupRepository;
    }

    @Override
    public String checkName() {
        return "TOPUP_CREDITS";
    }

    @Override
    public String description() {
        return "Each top-up has exactly one TOPUP credit on its wallet for the top-up amount";
    }

    @Override
    public String referenceType() {
        return "TOPUP";
    }

    @Override
    public List<Movement> findAfter(UUID afterId, int limit) {
        return topupRepository.findMovementsAfter(afterId, limit);
    }
}

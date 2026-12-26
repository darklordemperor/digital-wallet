package com.example.wallet.interbank.application.usecase;

import com.example.wallet.interbank.application.port.out.BankTransferRepository;
import com.example.wallet.ledger.api.MovementSource;
import com.example.wallet.ledger.api.TransferNotes;
import com.example.wallet.transfer.api.OtherOutgoing;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;

/** What the ledger (for its checks and history) and the daily limit need to know about transfers to other banks. */
@Configuration
class BankTransferLedgerLinks {

    @Bean
    @Order(4)
    MovementSource bankOutMovements(BankTransferRepository repository) {
        return new Movements(
                repository,
                false,
                "BANK_OUT",
                "BANK_DEBITS",
                "Each transfer to another bank has exactly one BANK_OUT debit");
    }

    @Bean
    @Order(5)
    MovementSource bankRefundMovements(BankTransferRepository repository) {
        return new Movements(
                repository,
                true,
                "BANK_REFUND",
                "BANK_REFUNDS",
                "Each returned transfer has exactly one BANK_REFUND credit, and no other transfer has one");
    }

    @Bean
    OtherOutgoing bankTransfersToday(BankTransferRepository repository) {
        return repository::sumSince;
    }

    @Bean
    TransferNotes bankTransferNotes(BankTransferRepository repository) {
        return new TransferNotes() {
            @Override
            public Set<String> referenceTypes() {
                return Set.of("BANK_OUT", "BANK_REFUND");
            }

            @Override
            public Map<UUID, TransferNote> findNotes(Collection<UUID> ids) {
                return repository.findNotes(ids);
            }
        };
    }

    private record Movements(
            BankTransferRepository repository,
            boolean refunds,
            String referenceType,
            String checkName,
            String description)
            implements MovementSource {

        @Override
        public List<Movement> findAfter(UUID afterId, int limit) {
            return repository.findMovementsAfter(refunds, afterId, limit);
        }
    }
}

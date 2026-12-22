package com.example.wallet.ledger.application.usecase;

import com.example.wallet.ledger.api.LedgerTotals;
import com.example.wallet.ledger.application.port.out.LedgerEntryRepository;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class LedgerTotalsService implements LedgerTotals {

    private final LedgerEntryRepository ledgerEntryRepository;

    public LedgerTotalsService(LedgerEntryRepository ledgerEntryRepository) {
        this.ledgerEntryRepository = ledgerEntryRepository;
    }

    @Override
    public Totals between(UUID walletId, Instant start, Instant end) {
        return ledgerEntryRepository.sumBetween(walletId, start, end);
    }
}

package com.example.wallet.reporting.application.port.out;

import com.example.wallet.reporting.domain.model.MonthlySummary;
import com.example.wallet.shared.domain.model.BangkokMonth;
import java.time.Instant;
import java.util.UUID;

public interface MonthlySummaryRepository {

    /** Sums the wallet's ledger entries in [month.start, month.endExclusive). */
    MonthlySummary summarize(UUID walletId, BangkokMonth month, Instant computedAt);
}

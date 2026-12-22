package com.example.wallet.reporting.application.port.out;

import com.example.wallet.reporting.domain.model.DailySummaryPoint;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface DailySummaryRepository {

    void recordTransferOut(UUID walletId, LocalDate date, BigDecimal amount);

    void recordTransferIn(UUID walletId, LocalDate date, BigDecimal amount);

    void subtractTransferOut(UUID walletId, LocalDate date, BigDecimal amount);

    void subtractTransferIn(UUID walletId, LocalDate date, BigDecimal amount);

    List<DailySummaryPoint> findByWalletIdAndDateRange(UUID walletId, LocalDate fromDate, LocalDate toDate);
}

package com.example.wallet.reporting.application.port.out;

import com.example.wallet.reporting.domain.model.MonthlyStatement;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MonthlyStatementRepository {

    boolean exists(UUID walletId, YearMonth month);

    /** Inserts unless (wallet, month) already exists; returns whether a row was written. */
    boolean insertIfAbsent(MonthlyStatement statement);

    Optional<MonthlyStatement> findByUserAndMonth(UUID userId, YearMonth month);

    /** Newest first, without the PDF bytes. */
    List<MonthlyStatement> listByUser(UUID userId);
}

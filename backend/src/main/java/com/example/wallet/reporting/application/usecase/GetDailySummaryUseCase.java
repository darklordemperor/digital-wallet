package com.example.wallet.reporting.application.usecase;

import com.example.wallet.ledger.application.port.out.WalletRepository;
import com.example.wallet.ledger.domain.model.Wallet;
import com.example.wallet.reporting.application.port.out.DailySummaryRepository;
import com.example.wallet.reporting.domain.model.DailySummaryPoint;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GetDailySummaryUseCase {

    private final WalletRepository walletRepository;
    private final DailySummaryRepository dailySummaryRepository;
    private final Clock clock;

    public GetDailySummaryUseCase(
            WalletRepository walletRepository, DailySummaryRepository dailySummaryRepository, Clock clock) {
        this.walletRepository = walletRepository;
        this.dailySummaryRepository = dailySummaryRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<DailySummaryPoint> execute(UUID userId, int days) {
        Wallet wallet = walletRepository
                .findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("WALLET_NOT_FOUND", "Wallet not found."));

        LocalDate today = LocalDate.now(clock.withZone(ZoneOffset.UTC));
        LocalDate startDate = today.minusDays(days - 1L);

        Map<LocalDate, DailySummaryPoint> byDate =
                dailySummaryRepository.findByWalletIdAndDateRange(wallet.id(), startDate, today).stream()
                        .collect(Collectors.toMap(DailySummaryPoint::date, Function.identity()));

        List<DailySummaryPoint> result = new ArrayList<>(days);
        for (int i = 0; i < days; i++) {
            LocalDate d = startDate.plusDays(i);
            result.add(byDate.getOrDefault(d, new DailySummaryPoint(d, BigDecimal.ZERO, BigDecimal.ZERO, 0)));
        }
        return result;
    }
}

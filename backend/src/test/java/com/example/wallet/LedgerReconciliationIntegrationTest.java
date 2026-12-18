package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.wallet.application.port.out.UserRepository;
import com.example.wallet.application.port.out.WalletRepository;
import com.example.wallet.application.usecase.ReconcileLedgerUseCase;
import com.example.wallet.application.usecase.TopupUseCase;
import com.example.wallet.domain.model.ReconciliationReport;
import com.example.wallet.domain.model.User;
import com.example.wallet.domain.model.Wallet;
import io.micrometer.core.instrument.MeterRegistry;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class LedgerReconciliationIntegrationTest {

    @Autowired
    private ReconcileLedgerUseCase reconcileLedgerUseCase;

    @Autowired
    private TopupUseCase topupUseCase;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private MeterRegistry meterRegistry;

    @Test
    void walletWhoseBalanceDriftsFromItsLedgerShouldBeReported() {
        User user = userRepository.insert("recon-" + UUID.randomUUID() + "@example.com", "hash", "Recon");
        Wallet wallet = walletRepository.insert(user.id());
        topupUseCase.execute(user.id(), "recon-" + UUID.randomUUID(), new BigDecimal("100.00"), "req");

        ReconciliationReport clean = reconcileLedgerUseCase.run();
        assertThat(clean.mismatches()).noneMatch(m -> m.walletId().equals(wallet.id()));
        assertThat(clean.walletsChecked()).isPositive();

        // Simulate a bug that changed the balance without a ledger entry.
        setBalance(wallet.id(), new BigDecimal("150.00"));
        try {
            ReconciliationReport report = reconcileLedgerUseCase.run();

            assertThat(report.consistent()).isFalse();
            assertThat(report.mismatches())
                    .filteredOn(m -> m.walletId().equals(wallet.id()))
                    .singleElement()
                    .satisfies(m -> {
                        assertThat(m.walletBalance()).isEqualByComparingTo("150.00");
                        assertThat(m.ledgerBalance()).isEqualByComparingTo("100.00");
                        assertThat(m.difference()).isEqualByComparingTo("50.00");
                    });
            assertThat(meterRegistry
                            .get("wallet.reconciliation.mismatch.count")
                            .gauge()
                            .value())
                    .isEqualTo(report.mismatchCount());
        } finally {
            // Restore so other tests sharing this database see a consistent ledger.
            setBalance(wallet.id(), new BigDecimal("100.00"));
        }
    }

    private void setBalance(UUID walletId, BigDecimal balance) {
        jdbcClient
                .sql("UPDATE wallets SET balance = :balance WHERE id = :id")
                .param("balance", balance)
                .param("id", walletId)
                .update();
    }
}

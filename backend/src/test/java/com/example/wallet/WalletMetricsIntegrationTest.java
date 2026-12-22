package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.wallet.identity.application.usecase.RegisterUseCase;
import com.example.wallet.ledger.domain.exception.InsufficientBalanceException;
import com.example.wallet.payment.application.usecase.TopupUseCase;
import com.example.wallet.transfer.application.usecase.TransferUseCase;
import io.micrometer.core.instrument.MeterRegistry;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class WalletMetricsIntegrationTest {

    @Autowired
    private MeterRegistry meterRegistry;

    @Autowired
    private RegisterUseCase registerUseCase;

    @Autowired
    private TopupUseCase topupUseCase;

    @Autowired
    private TransferUseCase transferUseCase;

    @Test
    void countersShouldCountCommittedWorkOnlyAndSkipReplays() {
        UUID alice = register("metrics-alice");
        String bobEmail = "metrics-bob-" + UUID.randomUUID() + "@example.com";
        registerUseCase.execute(bobEmail, "StrongPassword123!", "Bob", "req");

        double topupsBefore = count("wallet.topups.completed");
        double transfersBefore = count("wallet.transfers.completed");

        String topupKey = "m-top-" + UUID.randomUUID();
        topupUseCase.execute(alice, topupKey, new BigDecimal("100.00"), "req");
        topupUseCase.execute(alice, topupKey, new BigDecimal("100.00"), "req"); // replay

        String transferKey = "m-tr-" + UUID.randomUUID();
        transferUseCase.execute(alice, transferKey, bobEmail, new BigDecimal("40.00"), null, "req");
        transferUseCase.execute(alice, transferKey, bobEmail, new BigDecimal("40.00"), null, "req"); // replay
        // Rolled back -> not counted.
        assertThatThrownBy(() -> transferUseCase.execute(
                        alice, "m-tr-" + UUID.randomUUID(), bobEmail, new BigDecimal("999.00"), null, "req"))
                .isInstanceOf(InsufficientBalanceException.class);

        assertThat(count("wallet.topups.completed") - topupsBefore).isEqualTo(1.0);
        assertThat(count("wallet.transfers.completed") - transfersBefore).isEqualTo(1.0);
        assertThat(meterRegistry.get("wallet.outbox.pending").gauge().value()).isGreaterThanOrEqualTo(0);
        assertThat(meterRegistry.get("wallet.outbox.oldest.pending.age").gauge().value())
                .isGreaterThanOrEqualTo(0);
    }

    private UUID register(String prefix) {
        return registerUseCase
                .execute(prefix + "-" + UUID.randomUUID() + "@example.com", "StrongPassword123!", "Alice", "req")
                .user()
                .id();
    }

    private double count(String name) {
        return meterRegistry.get(name).counter().count();
    }
}

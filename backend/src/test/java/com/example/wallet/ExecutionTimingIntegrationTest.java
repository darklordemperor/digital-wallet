package com.example.wallet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.wallet.identity.application.port.out.UserRepository;
import com.example.wallet.identity.domain.model.User;
import com.example.wallet.ledger.application.port.out.WalletRepository;
import com.example.wallet.ledger.domain.exception.InsufficientBalanceException;
import com.example.wallet.payment.application.usecase.TopupUseCase;
import com.example.wallet.transfer.application.usecase.TransferUseCase;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/** @TrackExecutionTime through the real Spring proxy: one sample per call, outcome tag, rollback unchanged. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class ExecutionTimingIntegrationTest {

    @Autowired
    private TransferUseCase transferUseCase;

    @Autowired
    private TopupUseCase topupUseCase;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private WalletRepository walletRepository;

    @Autowired
    private MeterRegistry registry;

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    void successAndFailureShouldEachBeRecordedOnceWithTheOriginalResult() {
        assertThat(AopUtils.isAopProxy(transferUseCase)).isTrue();
        User sender = newUser("timing-sender");
        User recipient = newUser("timing-recipient");
        long topupsBefore = count("topup", "success");
        topupUseCase.execute(sender.id(), "timing-" + UUID.randomUUID(), new BigDecimal("50.00"), "req");
        assertThat(count("topup", "success")).isEqualTo(topupsBefore + 1);

        long successBefore = count("transfer", "success");
        long errorBefore = count("transfer", "error");

        // The email overload delegates to another overload of the same class: self-invocation is not
        // intercepted again, so this is exactly one sample.
        var result = transferUseCase.execute(
                sender.id(), "timing-" + UUID.randomUUID(), recipient.email(), new BigDecimal("20.00"), null, "req");
        assertThat(result.amount()).isEqualByComparingTo("20.00");
        assertThat(count("transfer", "success")).isEqualTo(successBefore + 1);

        assertThatThrownBy(() -> transferUseCase.execute(
                        sender.id(),
                        "timing-" + UUID.randomUUID(),
                        recipient.email(),
                        new BigDecimal("999.00"),
                        null,
                        "req"))
                .isInstanceOf(InsufficientBalanceException.class);
        assertThat(count("transfer", "error")).isEqualTo(errorBefore + 1);
        assertThat(count("transfer", "success")).isEqualTo(successBefore + 1);

        // The failed transfer rolled back as before: the sender's balance only reflects the first transfer.
        BigDecimal balance = jdbcClient
                .sql("SELECT balance FROM wallets WHERE user_id = :id")
                .param("id", sender.id())
                .query(BigDecimal.class)
                .single();
        assertThat(balance).isEqualByComparingTo("30.00");
    }

    private long count(String operation, String outcome) {
        Timer timer = registry.find("wallet.usecase.duration")
                .tag("operation", operation)
                .tag("outcome", outcome)
                .timer();
        return timer == null ? 0 : timer.count();
    }

    private User newUser(String prefix) {
        User user = userRepository.insert(prefix + "-" + UUID.randomUUID() + "@example.com", "hash", "Timing");
        walletRepository.insert(user.id());
        return user;
    }
}

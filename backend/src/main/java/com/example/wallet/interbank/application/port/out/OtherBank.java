package com.example.wallet.interbank.application.port.out;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * The other bank. Every call either gives its answer or throws {@link NoAnswerException}, which says nothing about what
 * happened there: the money may have arrived or not.
 */
public interface OtherBank {

    boolean configured();

    /** Repeating it with the same id does not pay twice. */
    Answer send(Order order);

    /**
     * Asks the bank not to carry out the order any more. If it has already paid, it answers {@code COMPLETED}. After
     * {@code CANCELLED} it refuses this id forever, also if an old {@link #send} arrives late.
     */
    Answer cancel(UUID id);

    /** What the bank has paid out from {@code from} (inclusive) to {@code to} (exclusive). */
    List<Payment> payments(Instant from, Instant to);

    record Order(UUID id, String accountNumber, BigDecimal amount, String note) {}

    record Answer(State state, String reason) {}

    record Payment(UUID id, BigDecimal amount, Instant completedAt) {}

    enum State {
        PROCESSING,
        COMPLETED,
        REJECTED,
        CANCELLED
    }

    class NoAnswerException extends RuntimeException {

        public NoAnswerException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}

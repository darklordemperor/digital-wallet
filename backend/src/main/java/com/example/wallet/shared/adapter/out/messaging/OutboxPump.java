package com.example.wallet.shared.adapter.out.messaging;

import com.example.wallet.shared.application.port.out.OutboxSignal;
import jakarta.annotation.PreDestroy;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Decides when the outbox is published: right after a commit that wrote to it, and every second in any case. The commit
 * signal is only a shortcut. It is lost when this instance stops or Kafka is down, and the regular run then publishes
 * the row.
 *
 * <p>PostgreSQL's LISTEN/NOTIFY would wake other instances too, but it makes all commits that notify wait for each
 * other, and the instance that commits can publish the row itself.
 */
@Component
public class OutboxPump implements OutboxSignal {

    private static final Logger log = LoggerFactory.getLogger(OutboxPump.class);

    private static final long BUSY_WAIT_MS = 20;
    private static final int MAX_BUSY_ATTEMPTS = 25;

    private final OutboxEventPublisher publisher;
    private final boolean publishAfterCommit;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().name("outbox-pump").factory());
    private final AtomicBoolean runQueued = new AtomicBoolean();

    public OutboxPump(
            OutboxEventPublisher publisher,
            @Value("${wallet.outbox.publish-after-commit:true}") boolean publishAfterCommit) {
        this.publisher = publisher;
        this.publishAfterCommit = publishAfterCommit;
    }

    @Override
    public void eventWritten() {
        if (publishAfterCommit && TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status == STATUS_COMMITTED) {
                        wake();
                    }
                }
            });
        }
    }

    @Scheduled(fixedDelayString = "${wallet.outbox.poll-delay-ms:1000}")
    void poll() {
        wake();
    }

    /** Many commits at once need only one more run after the current one. */
    private void wake() {
        if (!executor.isShutdown() && runQueued.compareAndSet(false, true)) {
            executor.execute(this::drain);
        }
    }

    /**
     * One thread per instance, and one instance at a time. So the events of one user or transfer leave in the order
     * they were written.
     */
    private void drain() {
        runQueued.set(false);
        try {
            int published;
            int attempts = 0;
            do {
                published = publisher.publishPendingEvents();
                if (published == OutboxEventPublisher.BUSY) {
                    // The other instance may have read the outbox before our commit, so look again soon. If it takes
                    // longer, Kafka is probably slow or down, and the regular run is soon enough.
                    Thread.sleep(BUSY_WAIT_MS);
                    attempts++;
                }
            } while (published == OutboxEventPublisher.BATCH_SIZE
                    || (published == OutboxEventPublisher.BUSY && attempts < MAX_BUSY_ATTEMPTS));
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (RuntimeException ex) {
            log.error("Publishing the outbox failed; the next run tries again", ex);
        }
    }

    /** Lets the current run end; what it does not reach stays in the outbox for the next start. */
    @PreDestroy
    void stop() throws InterruptedException {
        executor.shutdown();
        if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
            executor.shutdownNow();
        }
    }
}

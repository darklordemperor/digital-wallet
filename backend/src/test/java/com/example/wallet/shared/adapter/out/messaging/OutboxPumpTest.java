package com.example.wallet.shared.adapter.out.messaging;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionSynchronizationUtils;

class OutboxPumpTest {

    private static final int FULL = OutboxEventPublisher.BATCH_SIZE;

    private final OutboxEventPublisher publisher = mock(OutboxEventPublisher.class);
    private final OutboxPump pump = new OutboxPump(publisher, true);

    @AfterEach
    void stop() throws InterruptedException {
        pump.stop();
    }

    @Test
    void commitShouldPublishUntilNothingIsLeft() {
        given(publisher.publishPendingEvents()).willReturn(FULL, FULL, 3);
        complete(pump, TransactionSynchronization.STATUS_COMMITTED);
        verify(publisher, timeout(2000).times(3)).publishPendingEvents();
    }

    @Test
    void whileAnotherInstancePublishesItShouldAskAgainSoon() {
        given(publisher.publishPendingEvents()).willReturn(OutboxEventPublisher.BUSY, OutboxEventPublisher.BUSY, 1);
        complete(pump, TransactionSynchronization.STATUS_COMMITTED);
        verify(publisher, timeout(900).times(3)).publishPendingEvents();
    }

    @Test
    void rollbackShouldNotPublish() throws InterruptedException {
        complete(pump, TransactionSynchronization.STATUS_ROLLED_BACK);
        pump.stop();
        verify(publisher, never()).publishPendingEvents();
    }

    @Test
    void failedRunShouldNotStopTheNextOne() {
        given(publisher.publishPendingEvents())
                .willThrow(new IllegalStateException("database is down"))
                .willReturn(0);
        pump.poll();
        verify(publisher, timeout(2000)).publishPendingEvents();
        pump.poll();
        verify(publisher, timeout(2000).times(2)).publishPendingEvents();
    }

    @Test
    void withTheShortcutOffOnlyTheRegularRunShouldPublish() throws InterruptedException {
        OutboxPump pollOnly = new OutboxPump(publisher, false);
        complete(pollOnly, TransactionSynchronization.STATUS_COMMITTED);
        pollOnly.poll();
        pollOnly.stop();
        verify(publisher, times(1)).publishPendingEvents();
    }

    private static void complete(OutboxPump pump, int status) {
        TransactionSynchronizationManager.initSynchronization();
        try {
            pump.eventWritten();
            TransactionSynchronizationUtils.invokeAfterCompletion(
                    TransactionSynchronizationManager.getSynchronizations(), status);
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }
}

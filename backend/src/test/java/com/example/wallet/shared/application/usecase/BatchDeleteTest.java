package com.example.wallet.shared.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class BatchDeleteTest {

    private static final Instant CUTOFF = Instant.parse("2026-12-18T03:45:00Z");

    private final BatchDelete delete = mock(BatchDelete.class);

    @Test
    void shouldKeepDeletingWhileBatchesAreFull() {
        given(delete.apply(CUTOFF, BatchDelete.BATCH_SIZE)).willReturn(1000, 1000, 4);

        assertThat(BatchDelete.run(CUTOFF, delete)).isEqualTo(2004);
        then(delete).should(times(3)).apply(CUTOFF, BatchDelete.BATCH_SIZE);
    }

    @Test
    void shouldStopAfterOneBatchThatIsNotFull() {
        given(delete.apply(CUTOFF, BatchDelete.BATCH_SIZE)).willReturn(0);

        assertThat(BatchDelete.run(CUTOFF, delete)).isZero();
        then(delete).should(times(1)).apply(CUTOFF, BatchDelete.BATCH_SIZE);
    }
}

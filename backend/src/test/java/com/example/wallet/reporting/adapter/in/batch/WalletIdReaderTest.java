package com.example.wallet.reporting.adapter.in.batch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import com.example.wallet.ledger.api.WalletAccounts;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.batch.infrastructure.item.ExecutionContext;

class WalletIdReaderTest {

    private static final UUID A = new UUID(0, 1);
    private static final UUID B = new UUID(0, 2);
    private static final UUID C = new UUID(0, 3);

    private final WalletAccounts wallets = mock(WalletAccounts.class);

    @Test
    void readsEveryPageAndThenEnds() {
        given(wallets.findIdsAfter(null, 2)).willReturn(List.of(A, B));
        given(wallets.findIdsAfter(B, 2)).willReturn(List.of(C));
        given(wallets.findIdsAfter(C, 2)).willReturn(List.of());
        WalletIdReader reader = new WalletIdReader(wallets, 2);
        reader.open(new ExecutionContext());

        assertThat(List.of(reader.read(), reader.read(), reader.read())).containsExactly(A, B, C);
        assertThat(reader.read()).isNull();
    }

    @Test
    void restartContinuesAfterTheLastSavedId() {
        given(wallets.findIdsAfter(null, 2)).willReturn(List.of(A, B));
        given(wallets.findIdsAfter(A, 2)).willReturn(List.of(B, C));
        ExecutionContext checkpoint = new ExecutionContext();
        WalletIdReader first = new WalletIdReader(wallets, 2);
        first.open(checkpoint);
        first.read();
        first.update(checkpoint);
        first.read(); // read but never committed

        WalletIdReader restarted = new WalletIdReader(wallets, 2);
        restarted.open(checkpoint);

        assertThat(restarted.read()).isEqualTo(B);
        assertThat(restarted.read()).isEqualTo(C);
    }
}

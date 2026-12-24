package com.example.wallet.reporting.adapter.in.batch;

import com.example.wallet.ledger.api.WalletAccounts;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.UUID;
import org.springframework.batch.infrastructure.item.ExecutionContext;
import org.springframework.batch.infrastructure.item.ItemStreamReader;

/** Reads every wallet id in order. The last id read is the checkpoint, so a restarted job continues after it. */
class WalletIdReader implements ItemStreamReader<UUID> {

    private static final String LAST_ID = "statementWalletReader.lastId";

    private final WalletAccounts walletAccounts;
    private final int pageSize;
    private final Deque<UUID> page = new ArrayDeque<>();
    private UUID lastId;

    WalletIdReader(WalletAccounts walletAccounts, int pageSize) {
        this.walletAccounts = walletAccounts;
        this.pageSize = pageSize;
    }

    @Override
    public void open(ExecutionContext context) {
        page.clear();
        lastId = context.containsKey(LAST_ID) ? UUID.fromString(context.getString(LAST_ID)) : null;
    }

    @Override
    public UUID read() {
        if (page.isEmpty()) {
            page.addAll(walletAccounts.findIdsAfter(lastId, pageSize));
        }
        UUID next = page.poll();
        if (next != null) {
            lastId = next;
        }
        return next;
    }

    @Override
    public void update(ExecutionContext context) {
        if (lastId != null) {
            context.putString(LAST_ID, lastId.toString());
        }
    }
}

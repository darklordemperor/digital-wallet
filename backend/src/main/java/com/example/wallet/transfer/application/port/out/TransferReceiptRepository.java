package com.example.wallet.transfer.application.port.out;

import com.example.wallet.transfer.domain.model.TransferReceiptRow;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

public interface TransferReceiptRepository {

    Optional<TransferReceiptRow> find(UUID transferId);

    /** Balance of {@code walletId} right after this transfer, from its ledger entry. */
    Optional<BigDecimal> balanceAfter(UUID transferId, UUID walletId);
}

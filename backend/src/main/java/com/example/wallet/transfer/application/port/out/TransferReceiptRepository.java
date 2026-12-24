package com.example.wallet.transfer.application.port.out;

import com.example.wallet.transfer.domain.model.SentTransfer;
import java.util.Optional;
import java.util.UUID;

public interface TransferReceiptRepository {

    Optional<SentTransfer> find(UUID transferId);
}

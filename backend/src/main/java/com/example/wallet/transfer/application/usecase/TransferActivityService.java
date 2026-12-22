package com.example.wallet.transfer.application.usecase;

import com.example.wallet.transfer.api.TransferActivity;
import com.example.wallet.transfer.application.port.out.TransferRepository;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class TransferActivityService implements TransferActivity {

    private final TransferRepository transferRepository;

    public TransferActivityService(TransferRepository transferRepository) {
        this.transferRepository = transferRepository;
    }

    @Override
    public long countSentBetween(UUID fromWalletId, Instant from, Instant to) {
        return transferRepository.countSentBetween(fromWalletId, from, to);
    }
}

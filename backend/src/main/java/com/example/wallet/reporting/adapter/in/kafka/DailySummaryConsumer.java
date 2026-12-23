package com.example.wallet.reporting.adapter.in.kafka;

import com.example.wallet.reporting.application.port.out.DailySummaryRepository;
import com.example.wallet.shared.adapter.in.kafka.EventIds;
import com.example.wallet.shared.adapter.in.kafka.TransferCompletedEvent;
import com.example.wallet.shared.application.port.out.ProcessedEventRepository;
import com.example.wallet.shared.config.KafkaConfig;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Component
public class DailySummaryConsumer {

    static final String CONSUMER_GROUP = "wallet-summary-group";

    private final ProcessedEventRepository processedEventRepository;
    private final DailySummaryRepository dailySummaryRepository;
    private final ObjectMapper objectMapper;

    public DailySummaryConsumer(
            ProcessedEventRepository processedEventRepository,
            DailySummaryRepository dailySummaryRepository,
            ObjectMapper objectMapper) {
        this.processedEventRepository = processedEventRepository;
        this.dailySummaryRepository = dailySummaryRepository;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = KafkaConfig.TRANSFER_COMPLETED_TOPIC, groupId = CONSUMER_GROUP)
    @Transactional
    public void onTransferCompleted(ConsumerRecord<String, String> record) {
        TransferCompletedEvent event = objectMapper.readValue(record.value(), TransferCompletedEvent.class);
        UUID eventId = EventIds.resolve(record, event.transferId());

        if (!processedEventRepository.markProcessedIfNew(CONSUMER_GROUP, eventId)) {
            return;
        }

        LocalDate summaryDate = event.occurredAt().atOffset(ZoneOffset.UTC).toLocalDate();
        inLockOrder(
                event.fromWalletId(),
                () -> dailySummaryRepository.recordTransferOut(event.fromWalletId(), summaryDate, event.amount()),
                event.toWalletId(),
                () -> dailySummaryRepository.recordTransferIn(event.toWalletId(), summaryDate, event.amount()));
    }

    @KafkaListener(topics = KafkaConfig.TRANSFER_REVERSED_TOPIC, groupId = CONSUMER_GROUP)
    @Transactional
    public void onTransferReversed(ConsumerRecord<String, String> record) {
        TransferReversedEvent event = objectMapper.readValue(record.value(), TransferReversedEvent.class);
        UUID eventId = EventIds.resolve(record, event.reversalId());

        if (!processedEventRepository.markProcessedIfNew(CONSUMER_GROUP, eventId)) {
            return;
        }

        LocalDate summaryDate =
                event.originalTransferAt().atOffset(ZoneOffset.UTC).toLocalDate();
        inLockOrder(
                event.fromWalletId(),
                () -> dailySummaryRepository.subtractTransferOut(event.fromWalletId(), summaryDate, event.amount()),
                event.toWalletId(),
                () -> dailySummaryRepository.subtractTransferIn(event.toWalletId(), summaryDate, event.amount()));
    }

    /**
     * Lower wallet id first, like transfers lock wallets. A new summary row locks its wallet through the foreign key,
     * so another order can deadlock with a transfer, or with another consumer. Text order is PostgreSQL's UUID order.
     */
    private static void inLockOrder(UUID wallet, Runnable update, UUID otherWallet, Runnable otherUpdate) {
        if (wallet.toString().compareTo(otherWallet.toString()) <= 0) {
            update.run();
            otherUpdate.run();
        } else {
            otherUpdate.run();
            update.run();
        }
    }

    public record TransferReversedEvent(
            UUID reversalId,
            UUID transferId,
            UUID fromWalletId,
            UUID toWalletId,
            BigDecimal amount,
            Instant originalTransferAt) {}
}

package com.example.wallet.adapter.in.kafka;

import com.example.wallet.application.port.out.DailySummaryRepository;
import com.example.wallet.application.port.out.ProcessedEventRepository;
import com.example.wallet.config.KafkaConfig;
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
        UUID eventId = TransferNotificationConsumer.resolveEventId(record, event.transferId());

        if (!processedEventRepository.markProcessedIfNew(CONSUMER_GROUP, eventId)) {
            return;
        }

        LocalDate summaryDate = event.occurredAt().atOffset(ZoneOffset.UTC).toLocalDate();
        dailySummaryRepository.recordTransferOut(event.fromWalletId(), summaryDate, event.amount());
        dailySummaryRepository.recordTransferIn(event.toWalletId(), summaryDate, event.amount());
    }
}

package com.example.wallet.risk.adapter.in.kafka;

import com.example.wallet.risk.application.usecase.RiskAlertUseCase;
import com.example.wallet.shared.adapter.in.kafka.EventIds;
import com.example.wallet.shared.adapter.in.kafka.TransferCompletedEvent;
import com.example.wallet.shared.application.port.out.ProcessedEventRepository;
import com.example.wallet.shared.config.KafkaConfig;
import java.time.Instant;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/**
 * Evaluates fraud / velocity rules for every committed transfer. Runs outside the transfer transaction, so a slow or
 * failing rule never delays or rolls back money movement; failures are retried and then dead-lettered like the
 * other consumers.
 */
@Component
public class RiskAlertConsumer {

    static final String CONSUMER_GROUP = "wallet-risk-group";

    private final ProcessedEventRepository processedEventRepository;
    private final RiskAlertUseCase riskAlertUseCase;
    private final ObjectMapper objectMapper;

    public RiskAlertConsumer(
            ProcessedEventRepository processedEventRepository,
            RiskAlertUseCase riskAlertUseCase,
            ObjectMapper objectMapper) {
        this.processedEventRepository = processedEventRepository;
        this.riskAlertUseCase = riskAlertUseCase;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = KafkaConfig.TRANSFER_COMPLETED_TOPIC, groupId = CONSUMER_GROUP)
    @Transactional
    public void onTransferCompleted(ConsumerRecord<String, String> record) {
        TransferCompletedEvent event = objectMapper.readValue(record.value(), TransferCompletedEvent.class);
        UUID eventId = EventIds.resolve(record, event.transferId());

        // At-least-once delivery: the dedup row and the alerts commit together, so a redelivery adds nothing.
        if (!processedEventRepository.markProcessedIfNew(CONSUMER_GROUP, eventId)) {
            return;
        }
        Instant occurredAt = event.occurredAt() != null ? event.occurredAt() : Instant.now();
        riskAlertUseCase.evaluateTransfer(
                event.fromUserId(), event.fromWalletId(), event.transferId(), event.amount(), occurredAt);
    }
}

package com.example.wallet.payment.application.port.out;

import com.example.wallet.payment.domain.model.WebhookDelivery;
import com.example.wallet.shared.domain.model.PagedResult;
import java.util.Optional;
import java.util.UUID;

public interface WebhookDeliveryRepository {

    WebhookDelivery insert(
            UUID intentId,
            String eventId,
            String eventType,
            int httpStatus,
            String deliveryStatus,
            String errorMessage);

    Optional<WebhookDelivery> findById(UUID id);

    WebhookDelivery recordRetry(UUID id, int httpStatus, String deliveryStatus, String errorMessage);

    PagedResult<WebhookDelivery> findRecent(int page, int size);
}

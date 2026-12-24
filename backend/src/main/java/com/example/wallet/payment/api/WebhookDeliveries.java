package com.example.wallet.payment.api;

import com.example.wallet.shared.domain.model.PagedResult;
import java.util.UUID;

/** Payment gateway webhooks received so far, for the admin console. */
public interface WebhookDeliveries {

    PagedResult<WebhookDelivery> listWebhookDeliveries(int page, int size);

    /** Signs and processes the delivery again. A payment that was already credited is not credited twice. */
    WebhookDelivery retryWebhookDelivery(UUID deliveryId, String requestId);
}

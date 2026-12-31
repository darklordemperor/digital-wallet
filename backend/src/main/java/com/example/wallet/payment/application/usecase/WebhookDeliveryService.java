package com.example.wallet.payment.application.usecase;

import com.example.wallet.payment.api.WebhookDeliveries;
import com.example.wallet.payment.api.WebhookDelivery;
import com.example.wallet.payment.application.port.out.WebhookDeliveryRepository;
import com.example.wallet.shared.domain.exception.ResourceNotFoundException;
import com.example.wallet.shared.domain.model.PagedResult;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The back office view of the payment gateway's webhooks. */
@Service
public class WebhookDeliveryService implements WebhookDeliveries {

    private final WebhookDeliveryRepository webhookDeliveryRepository;
    private final MockPaymentGateway paymentGateway;

    WebhookDeliveryService(WebhookDeliveryRepository webhookDeliveryRepository, MockPaymentGateway paymentGateway) {
        this.webhookDeliveryRepository = webhookDeliveryRepository;
        this.paymentGateway = paymentGateway;
    }

    @Override
    @Transactional(readOnly = true)
    public PagedResult<WebhookDelivery> listWebhookDeliveries(int page, int size) {
        return webhookDeliveryRepository.findRecent(page, size);
    }

    /**
     * Replays a delivery through the normal handler. Only handled deliveries are recorded, so the intent is already
     * settled and the replay never moves money: it counts the attempt and keeps the recorded reason.
     */
    @Override
    @Transactional
    public WebhookDelivery retryWebhookDelivery(UUID deliveryId, String requestId) {
        WebhookDelivery existing = webhookDeliveryRepository
                .findById(deliveryId)
                .orElseThrow(() -> new ResourceNotFoundException("WEBHOOK_NOT_FOUND", "Webhook delivery not found."));
        paymentGateway.deliver(
                new WebhookEvent(
                        existing.eventId(), existing.eventType(), existing.intentId(), existing.errorMessage()),
                requestId);
        return webhookDeliveryRepository.recordRetry(deliveryId, 200, "DELIVERED", existing.errorMessage());
    }
}

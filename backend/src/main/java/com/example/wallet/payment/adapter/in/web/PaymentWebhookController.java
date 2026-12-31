package com.example.wallet.payment.adapter.in.web;

import com.example.wallet.payment.application.usecase.IntentView;
import com.example.wallet.payment.application.usecase.SettleCardTopupUseCase;
import com.example.wallet.payment.application.usecase.WebhookEvent;
import com.example.wallet.shared.config.RequestIdFilter;
import com.example.wallet.shared.domain.exception.InvalidInputException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.MDC;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.ObjectMapper;

@RestController
@RequestMapping("/api/v1/webhooks")
@Tag(name = "Webhooks", description = "HMAC-SHA256 signed payment gateway webhook receivers")
public class PaymentWebhookController {

    private final SettleCardTopupUseCase settleCardTopup;
    private final ObjectMapper objectMapper;

    public PaymentWebhookController(SettleCardTopupUseCase settleCardTopup, ObjectMapper objectMapper) {
        this.settleCardTopup = settleCardTopup;
        this.objectMapper = objectMapper;
    }

    @PostMapping("/payment-gateway")
    @Operation(summary = "Receive an HMAC-SHA256 signed payment gateway webhook (idempotent settlement)")
    public IntentView receive(
            @RequestHeader(value = "X-Webhook-Signature", required = false) String signature,
            @RequestBody String rawPayload) {
        WebhookEvent event;
        try {
            event = objectMapper.readValue(rawPayload, WebhookEvent.class);
        } catch (Exception ex) {
            throw new InvalidInputException("Malformed webhook JSON payload.");
        }
        return settleCardTopup.execute(signature, rawPayload, event, MDC.get(RequestIdFilter.REQUEST_ID_MDC_KEY));
    }
}

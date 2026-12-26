package com.example.wallet.interbank.adapter.out.bank;

import com.example.wallet.interbank.application.port.out.OtherBank;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** The other bank over HTTP: infra/other-bank plays its part. */
@Component
class HttpOtherBank implements OtherBank {

    private final boolean configured;
    private final RestClient client;

    HttpOtherBank(
            @Value("${wallet.other-bank.url:}") String url,
            @Value("${wallet.other-bank.api-key:}") String apiKey,
            @Value("${wallet.other-bank.timeout:PT3S}") Duration timeout) {
        this.configured = !url.isBlank();
        SimpleClientHttpRequestFactory requests = new SimpleClientHttpRequestFactory();
        requests.setConnectTimeout(timeout);
        requests.setReadTimeout(timeout);
        this.client = RestClient.builder()
                .baseUrl(configured ? url : "http://not-configured")
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .requestFactory(requests)
                .build();
    }

    @Override
    public boolean configured() {
        return configured;
    }

    @Override
    public Answer send(Order order) {
        return answer(() -> client.put()
                .uri("/transfers/{id}", order.id())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new OrderBody(order.accountNumber(), order.amount().toPlainString(), order.note()))
                .retrieve()
                .body(Answer.class));
    }

    @Override
    public Answer cancel(UUID id) {
        return answer(
                () -> client.post().uri("/transfers/{id}/cancel", id).retrieve().body(Answer.class));
    }

    @Override
    public List<Payment> payments(Instant from, Instant to) {
        return call(() -> client.get()
                .uri("/payments?from={from}&to={to}", from, to)
                .retrieve()
                .body(new ParameterizedTypeReference<List<Payment>>() {}));
    }

    private static Answer answer(Supplier<Answer> request) {
        Answer answer = call(request);
        if (answer.state() == null) {
            throw new NoAnswerException("Answer without a state", null);
        }
        return answer;
    }

    /**
     * Only a well-formed answer counts. Any error, also a 4xx, leaves open what happened: a proxy in between may have
     * written it.
     */
    private static <T> T call(Supplier<T> request) {
        T body;
        try {
            body = request.get();
        } catch (RestClientException ex) {
            throw new NoAnswerException(ex.getClass().getSimpleName(), ex);
        }
        if (body == null) {
            throw new NoAnswerException("Empty answer", null);
        }
        return body;
    }

    private record OrderBody(String accountNumber, String amount, String note) {}
}

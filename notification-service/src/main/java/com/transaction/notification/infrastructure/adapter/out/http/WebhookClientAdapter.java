package com.transaction.notification.infrastructure.adapter.out.http;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.transaction.notification.domain.port.out.WebhookClientPort;
import com.transaction.saga.NotifyWebhookCommand;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

@Component
public class WebhookClientAdapter implements WebhookClientPort {

    private static final Logger log = LoggerFactory.getLogger(WebhookClientAdapter.class);

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    private final ObjectMapper objectMapper;

    public WebhookClientAdapter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean deliver(NotifyWebhookCommand command) {
        try {
            String body = objectMapper.writeValueAsString(Map.of(
                    "transaction_id", command.transactionId().toString(),
                    "client_transaction_id", command.clientTransactionId(),
                    "status", command.status(),
                    "provider_reference", command.providerReference() != null ? command.providerReference() : "",
                    "amount_cents", command.amountCents(),
                    "currency", command.currencyCode()
            ));
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(command.webhookUrl()))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            boolean ok = response.statusCode() >= 200 && response.statusCode() < 300;
            if (!ok) {
                log.warn("Webhook {} returned status {}", command.webhookUrl(), response.statusCode());
            }
            return ok;
        } catch (Exception ex) {
            log.warn("Webhook delivery failed for {}: {}", command.webhookUrl(), ex.getMessage());
            return false;
        }
    }
}

package com.transaction.infrastructure.adapter.in.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.transaction.application.service.HandlePaymentProcessedService;
import com.transaction.observability.SagaCorrelation;
import com.transaction.saga.PaymentProcessedEvent;
import com.transaction.saga.SagaTopics;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class PaymentProcessedEventListener {

    private final ObjectMapper objectMapper;
    private final HandlePaymentProcessedService handlePaymentProcessedService;

    public PaymentProcessedEventListener(ObjectMapper objectMapper,
                                         HandlePaymentProcessedService handlePaymentProcessedService) {
        this.objectMapper = objectMapper;
        this.handlePaymentProcessedService = handlePaymentProcessedService;
    }

    @KafkaListener(topics = SagaTopics.PAYMENT_EVENTS, groupId = "orchestrator-service-payment-events")
    public void onMessage(String payload) throws Exception {
        PaymentProcessedEvent event = objectMapper.readValue(payload, PaymentProcessedEvent.class);
        SagaCorrelation.runWith(event.sagaId(), event.transactionId(),
                () -> handlePaymentProcessedService.handle(event));
    }
}

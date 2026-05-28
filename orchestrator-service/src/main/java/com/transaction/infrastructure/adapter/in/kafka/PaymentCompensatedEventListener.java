package com.transaction.infrastructure.adapter.in.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.transaction.application.service.HandlePaymentCompensatedService;
import com.transaction.observability.SagaCorrelation;
import com.transaction.saga.PaymentCompensatedEvent;
import com.transaction.saga.SagaTopics;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class PaymentCompensatedEventListener {

    private final ObjectMapper objectMapper;
    private final HandlePaymentCompensatedService handlePaymentCompensatedService;

    public PaymentCompensatedEventListener(ObjectMapper objectMapper,
                                           HandlePaymentCompensatedService handlePaymentCompensatedService) {
        this.objectMapper = objectMapper;
        this.handlePaymentCompensatedService = handlePaymentCompensatedService;
    }

    @KafkaListener(topics = SagaTopics.PAYMENT_COMPENSATED_EVENTS, groupId = "orchestrator-service-compensation-events")
    public void onMessage(String payload) throws Exception {
        PaymentCompensatedEvent event = objectMapper.readValue(payload, PaymentCompensatedEvent.class);
        SagaCorrelation.runWith(event.sagaId(), event.transactionId(),
                () -> handlePaymentCompensatedService.handle(event));
    }
}

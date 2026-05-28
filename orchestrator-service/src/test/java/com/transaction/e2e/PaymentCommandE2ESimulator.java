package com.transaction.e2e;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.transaction.saga.PaymentProcessedEvent;
import com.transaction.saga.ProcessPaymentCommand;
import com.transaction.saga.SagaTopics;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@Profile("e2e-test")
public class PaymentCommandE2ESimulator {

    private final ObjectMapper objectMapper;
    private final KafkaTemplate<String, String> kafkaTemplate;

    public PaymentCommandE2ESimulator(ObjectMapper objectMapper, KafkaTemplate<String, String> kafkaTemplate) {
        this.objectMapper = objectMapper;
        this.kafkaTemplate = kafkaTemplate;
    }

    @KafkaListener(topics = SagaTopics.PAYMENT_COMMANDS, groupId = "e2e-payment-simulator")
    public void onCommand(String payload) throws Exception {
        ProcessPaymentCommand command = objectMapper.readValue(payload, ProcessPaymentCommand.class);
        PaymentProcessedEvent event = new PaymentProcessedEvent(
                command.sagaId(),
                command.transactionId(),
                command.clientTransactionId(),
                true,
                "E2E-REF",
                null
        );
        kafkaTemplate.send(
                SagaTopics.PAYMENT_EVENTS,
                command.transactionId().toString(),
                objectMapper.writeValueAsString(event)
        );
    }
}

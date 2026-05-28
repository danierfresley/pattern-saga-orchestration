package com.transaction.payment.infrastructure.adapter.in.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.transaction.observability.SagaCorrelation;
import com.transaction.payment.application.service.ProcessPaymentService;
import com.transaction.saga.ProcessPaymentCommand;
import com.transaction.saga.SagaTopics;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class ProcessPaymentCommandListener {

    private final ObjectMapper objectMapper;
    private final ProcessPaymentService processPaymentService;

    public ProcessPaymentCommandListener(ObjectMapper objectMapper,
                                         ProcessPaymentService processPaymentService) {
        this.objectMapper = objectMapper;
        this.processPaymentService = processPaymentService;
    }

    @KafkaListener(topics = SagaTopics.PAYMENT_COMMANDS, groupId = "payment-service-commands")
    public void onMessage(String payload) throws Exception {
        ProcessPaymentCommand command = objectMapper.readValue(payload, ProcessPaymentCommand.class);
        SagaCorrelation.runWith(command.sagaId(), command.transactionId(),
                () -> processPaymentService.execute(command));
    }
}

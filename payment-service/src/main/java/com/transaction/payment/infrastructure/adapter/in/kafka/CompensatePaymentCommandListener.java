package com.transaction.payment.infrastructure.adapter.in.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.transaction.observability.SagaCorrelation;
import com.transaction.payment.application.service.CompensatePaymentService;
import com.transaction.saga.CompensatePaymentCommand;
import com.transaction.saga.SagaTopics;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class CompensatePaymentCommandListener {

    private final ObjectMapper objectMapper;
    private final CompensatePaymentService compensatePaymentService;

    public CompensatePaymentCommandListener(ObjectMapper objectMapper,
                                            CompensatePaymentService compensatePaymentService) {
        this.objectMapper = objectMapper;
        this.compensatePaymentService = compensatePaymentService;
    }

    @KafkaListener(topics = SagaTopics.COMPENSATE_PAYMENT_COMMANDS, groupId = "payment-service-compensation")
    public void onMessage(String payload) throws Exception {
        CompensatePaymentCommand command = objectMapper.readValue(payload, CompensatePaymentCommand.class);
        SagaCorrelation.runWith(command.sagaId(), command.transactionId(),
                () -> compensatePaymentService.execute(command));
    }
}

package com.transaction.payment.infrastructure.adapter.out.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.transaction.payment.domain.port.out.PaymentCompensationEventPublisherPort;
import com.transaction.payment.infrastructure.adapter.out.persistence.OutboxMessageEntity;
import com.transaction.payment.infrastructure.adapter.out.persistence.OutboxMessageJpaRepository;
import com.transaction.saga.PaymentCompensatedEvent;
import com.transaction.saga.SagaTopics;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

@Component
public class OutboxPaymentCompensationEventPublisherAdapter implements PaymentCompensationEventPublisherPort {

    private final OutboxMessageJpaRepository outboxRepository;
    private final ObjectMapper objectMapper;

    public OutboxPaymentCompensationEventPublisherAdapter(OutboxMessageJpaRepository outboxRepository,
                                                          ObjectMapper objectMapper) {
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    public void enqueue(PaymentCompensatedEvent event) {
        try {
            OutboxMessageEntity entity = new OutboxMessageEntity();
            entity.setId(UUID.randomUUID());
            entity.setTopic(SagaTopics.PAYMENT_COMPENSATED_EVENTS);
            entity.setMessageKey(event.transactionId().toString());
            entity.setPayload(objectMapper.writeValueAsString(event));
            entity.setCreatedAt(Instant.now());
            outboxRepository.save(entity);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize compensation event", ex);
        }
    }
}

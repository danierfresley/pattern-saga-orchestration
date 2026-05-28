package com.transaction.infrastructure.adapter.out.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.transaction.domain.port.out.SagaCommandPublisherPort;
import com.transaction.infrastructure.adapter.out.persistence.OutboxMessageEntity;
import com.transaction.infrastructure.adapter.out.persistence.OutboxMessageJpaRepository;
import com.transaction.saga.CompensatePaymentCommand;
import com.transaction.saga.NotifyWebhookCommand;
import com.transaction.saga.ProcessPaymentCommand;
import com.transaction.saga.SagaTopics;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

@Component
public class OutboxSagaCommandPublisherAdapter implements SagaCommandPublisherPort {

    private final OutboxMessageJpaRepository outboxRepository;
    private final ObjectMapper objectMapper;

    public OutboxSagaCommandPublisherAdapter(OutboxMessageJpaRepository outboxRepository,
                                             ObjectMapper objectMapper) {
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    public void enqueueProcessPayment(ProcessPaymentCommand command) {
        enqueue(SagaTopics.PAYMENT_COMMANDS, command.transactionId().toString(), command);
    }

    @Override
    public void enqueueNotifyWebhook(NotifyWebhookCommand command) {
        enqueue(SagaTopics.NOTIFICATION_COMMANDS, command.transactionId().toString(), command);
    }

    @Override
    public void enqueueCompensatePayment(CompensatePaymentCommand command) {
        enqueue(SagaTopics.COMPENSATE_PAYMENT_COMMANDS, command.transactionId().toString(), command);
    }

    private void enqueue(String topic, String key, Object payload) {
        try {
            OutboxMessageEntity entity = new OutboxMessageEntity();
            entity.setId(UUID.randomUUID());
            entity.setTopic(topic);
            entity.setMessageKey(key);
            entity.setPayload(objectMapper.writeValueAsString(payload));
            entity.setCreatedAt(Instant.now());
            outboxRepository.save(entity);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize outbox payload", ex);
        }
    }
}

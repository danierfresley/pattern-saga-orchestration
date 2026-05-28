package com.transaction.notification.infrastructure.adapter.out.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.transaction.notification.domain.port.out.NotificationEventPublisherPort;
import com.transaction.notification.infrastructure.adapter.out.persistence.OutboxMessageEntity;
import com.transaction.notification.infrastructure.adapter.out.persistence.OutboxMessageJpaRepository;
import com.transaction.saga.NotificationDeliveredEvent;
import com.transaction.saga.SagaTopics;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

@Component
public class OutboxNotificationEventPublisherAdapter implements NotificationEventPublisherPort {

    private final OutboxMessageJpaRepository outboxRepository;
    private final ObjectMapper objectMapper;

    public OutboxNotificationEventPublisherAdapter(OutboxMessageJpaRepository outboxRepository,
                                                   ObjectMapper objectMapper) {
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    public void enqueue(NotificationDeliveredEvent event) {
        try {
            OutboxMessageEntity entity = new OutboxMessageEntity();
            entity.setId(UUID.randomUUID());
            entity.setTopic(SagaTopics.NOTIFICATION_EVENTS);
            entity.setMessageKey(event.transactionId().toString());
            entity.setPayload(objectMapper.writeValueAsString(event));
            entity.setCreatedAt(Instant.now());
            outboxRepository.save(entity);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize notification event", ex);
        }
    }
}

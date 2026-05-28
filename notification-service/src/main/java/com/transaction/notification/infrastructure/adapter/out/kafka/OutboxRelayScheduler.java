package com.transaction.notification.infrastructure.adapter.out.kafka;

import com.transaction.observability.SagaKafkaPublishHelper;
import com.transaction.notification.infrastructure.adapter.out.persistence.OutboxMessageEntity;
import com.transaction.notification.infrastructure.adapter.out.persistence.OutboxMessageJpaRepository;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Component
public class OutboxRelayScheduler {

    private final OutboxMessageJpaRepository outboxRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    public OutboxRelayScheduler(OutboxMessageJpaRepository outboxRepository,
                                KafkaTemplate<String, String> kafkaTemplate) {
        this.outboxRepository = outboxRepository;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Scheduled(fixedDelayString = "${saga.outbox.relay-delay-ms:1000}")
    @Transactional
    public void publishPending() {
        List<OutboxMessageEntity> pending = outboxRepository.findUnpublished();
        for (OutboxMessageEntity message : pending) {
            ProducerRecord<String, String> record = SagaKafkaPublishHelper.toRecord(
                    message.getTopic(), message.getMessageKey(), message.getPayload());
            kafkaTemplate.send(record);
            message.setPublishedAt(Instant.now());
        }
    }
}

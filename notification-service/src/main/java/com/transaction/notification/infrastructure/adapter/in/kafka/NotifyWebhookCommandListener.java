package com.transaction.notification.infrastructure.adapter.in.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.transaction.notification.application.service.DeliverWebhookService;
import com.transaction.observability.SagaKafkaListenerSupport;
import com.transaction.saga.NotifyWebhookCommand;
import com.transaction.saga.SagaTopics;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class NotifyWebhookCommandListener {

    private final ObjectMapper objectMapper;
    private final DeliverWebhookService deliverWebhookService;

    public NotifyWebhookCommandListener(ObjectMapper objectMapper,
                                        DeliverWebhookService deliverWebhookService) {
        this.objectMapper = objectMapper;
        this.deliverWebhookService = deliverWebhookService;
    }

    @KafkaListener(topics = SagaTopics.NOTIFICATION_COMMANDS, groupId = "notification-service")
    public void onMessage(ConsumerRecord<String, String> record) throws Exception {
        SagaKafkaListenerSupport.runWithRecord(record, () -> {
            try {
                NotifyWebhookCommand command = objectMapper.readValue(record.value(), NotifyWebhookCommand.class);
                deliverWebhookService.execute(command);
            } catch (Exception ex) {
                throw new IllegalStateException("Failed to process notification command", ex);
            }
        });
    }
}

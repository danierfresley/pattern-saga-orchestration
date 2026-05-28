package com.transaction.e2e;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.transaction.saga.NotificationDeliveredEvent;
import com.transaction.saga.NotifyWebhookCommand;
import com.transaction.saga.SagaTopics;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@Profile("e2e-test")
public class NotificationCommandE2ESimulator {

    private final ObjectMapper objectMapper;
    private final KafkaTemplate<String, String> kafkaTemplate;

    public NotificationCommandE2ESimulator(ObjectMapper objectMapper, KafkaTemplate<String, String> kafkaTemplate) {
        this.objectMapper = objectMapper;
        this.kafkaTemplate = kafkaTemplate;
    }

    @KafkaListener(topics = SagaTopics.NOTIFICATION_COMMANDS, groupId = "e2e-notification-simulator")
    public void onCommand(String payload) throws Exception {
        NotifyWebhookCommand command = objectMapper.readValue(payload, NotifyWebhookCommand.class);
        NotificationDeliveredEvent event = new NotificationDeliveredEvent(
                command.sagaId(),
                command.transactionId(),
                true,
                "E2E webhook simulated"
        );
        kafkaTemplate.send(
                SagaTopics.NOTIFICATION_EVENTS,
                command.transactionId().toString(),
                objectMapper.writeValueAsString(event)
        );
    }
}

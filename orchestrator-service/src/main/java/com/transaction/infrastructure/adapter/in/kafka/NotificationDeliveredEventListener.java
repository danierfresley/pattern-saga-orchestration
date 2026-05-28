package com.transaction.infrastructure.adapter.in.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.transaction.application.service.HandleNotificationDeliveredService;
import com.transaction.observability.SagaCorrelation;
import com.transaction.saga.NotificationDeliveredEvent;
import com.transaction.saga.SagaTopics;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class NotificationDeliveredEventListener {

    private final ObjectMapper objectMapper;
    private final HandleNotificationDeliveredService handleNotificationDeliveredService;

    public NotificationDeliveredEventListener(ObjectMapper objectMapper,
                                              HandleNotificationDeliveredService handleNotificationDeliveredService) {
        this.objectMapper = objectMapper;
        this.handleNotificationDeliveredService = handleNotificationDeliveredService;
    }

    @KafkaListener(topics = SagaTopics.NOTIFICATION_EVENTS, groupId = "orchestrator-service-notification-events")
    public void onMessage(String payload) throws Exception {
        NotificationDeliveredEvent event = objectMapper.readValue(payload, NotificationDeliveredEvent.class);
        SagaCorrelation.runWith(event.sagaId(), event.transactionId(),
                () -> handleNotificationDeliveredService.handle(event));
    }
}

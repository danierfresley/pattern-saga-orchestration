package com.transaction.notification.application.service;

import com.transaction.notification.domain.port.out.NotificationEventPublisherPort;
import com.transaction.notification.domain.port.out.ProcessedNotificationCommandRepositoryPort;
import com.transaction.notification.domain.port.out.WebhookClientPort;
import com.transaction.saga.NotificationDeliveredEvent;
import com.transaction.saga.NotifyWebhookCommand;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeliverWebhookServiceTest {

    private RecordingWebhookClient webhookClient;
    private RecordingEventPublisher eventPublisher;
    private InMemoryProcessed processed;
    private DeliverWebhookService service;

    @BeforeEach
    void setUp() {
        webhookClient = new RecordingWebhookClient();
        eventPublisher = new RecordingEventPublisher();
        processed = new InMemoryProcessed();
        service = new DeliverWebhookService(processed, webhookClient, eventPublisher);
    }

    @Test
    void execute_deliversAndPublishesEvent() {
        UUID txId = UUID.randomUUID();
        service.execute(new NotifyWebhookCommand(
                txId, txId, "client-1", "https://example.com/hook",
                "APPROVED", "REF-1", 1000L, "COP"));

        assertTrue(webhookClient.delivered);
        assertEquals(1, eventPublisher.events.size());
        assertTrue(processed.ids.contains(txId));
    }

    private static final class RecordingWebhookClient implements WebhookClientPort {
        boolean delivered;

        @Override
        public boolean deliver(NotifyWebhookCommand command) {
            delivered = true;
            return true;
        }
    }

    private static final class RecordingEventPublisher implements NotificationEventPublisherPort {
        private final List<NotificationDeliveredEvent> events = new ArrayList<>();

        @Override
        public void enqueue(NotificationDeliveredEvent event) {
            events.add(event);
        }
    }

    private static final class InMemoryProcessed implements ProcessedNotificationCommandRepositoryPort {
        private final List<UUID> ids = new ArrayList<>();

        @Override
        public boolean existsByTransactionId(UUID transactionId) {
            return ids.contains(transactionId);
        }

        @Override
        public void markProcessed(UUID transactionId) {
            ids.add(transactionId);
        }
    }
}

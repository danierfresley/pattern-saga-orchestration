package com.transaction.notification.application.service;

import com.transaction.notification.domain.port.out.NotificationEventPublisherPort;
import com.transaction.notification.domain.port.out.ProcessedNotificationCommandRepositoryPort;
import com.transaction.notification.domain.port.out.WebhookClientPort;
import com.transaction.saga.NotificationDeliveredEvent;
import com.transaction.saga.NotifyWebhookCommand;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeliverWebhookService {

    private final ProcessedNotificationCommandRepositoryPort processedCommands;
    private final WebhookClientPort webhookClient;
    private final NotificationEventPublisherPort eventPublisher;

    public DeliverWebhookService(ProcessedNotificationCommandRepositoryPort processedCommands,
                                 WebhookClientPort webhookClient,
                                 NotificationEventPublisherPort eventPublisher) {
        this.processedCommands = processedCommands;
        this.webhookClient = webhookClient;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public void execute(NotifyWebhookCommand command) {
        if (processedCommands.existsByTransactionId(command.transactionId())) {
            return;
        }

        boolean delivered = webhookClient.deliver(command);
        NotificationDeliveredEvent event = new NotificationDeliveredEvent(
                command.sagaId(),
                command.transactionId(),
                delivered,
                delivered ? "Webhook accepted" : "Webhook delivery failed"
        );
        eventPublisher.enqueue(event);
        processedCommands.markProcessed(command.transactionId());
    }
}

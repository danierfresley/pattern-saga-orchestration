package com.transaction.application.service;

import com.transaction.application.metrics.TransactionMetrics;
import com.transaction.domain.model.Transaction;
import com.transaction.domain.model.TransactionStatus;
import com.transaction.domain.port.out.ProcessedSagaEventRepositoryPort;
import com.transaction.domain.port.out.SagaCommandPublisherPort;
import com.transaction.domain.port.out.TransactionRepository;
import com.transaction.saga.CompensatePaymentCommand;
import com.transaction.saga.NotificationDeliveredEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class HandleNotificationDeliveredService {

    private static final Logger log = LoggerFactory.getLogger(HandleNotificationDeliveredService.class);
    private static final String EVENT_TYPE = "NotificationDeliveredEvent";

    private final TransactionRepository transactionRepository;
    private final ProcessedSagaEventRepositoryPort processedEvents;
    private final SagaCommandPublisherPort sagaCommandPublisher;
    private final TransactionMetrics transactionMetrics;

    public HandleNotificationDeliveredService(TransactionRepository transactionRepository,
                                              ProcessedSagaEventRepositoryPort processedEvents,
                                              SagaCommandPublisherPort sagaCommandPublisher,
                                              TransactionMetrics transactionMetrics) {
        this.transactionRepository = transactionRepository;
        this.processedEvents = processedEvents;
        this.sagaCommandPublisher = sagaCommandPublisher;
        this.transactionMetrics = transactionMetrics;
    }

    @Transactional
    public void handle(NotificationDeliveredEvent event) {
        String eventId = EVENT_TYPE + ":" + event.transactionId();
        if (processedEvents.existsByEventId(eventId)) {
            return;
        }

        if (event.delivered()) {
            processedEvents.markProcessed(eventId, event.sagaId(), EVENT_TYPE);
            return;
        }

        Transaction transaction = transactionRepository.findById(event.transactionId())
                .orElseThrow(() -> new IllegalStateException("Transaction not found: " + event.transactionId()));

        if (transaction.status() != TransactionStatus.APPROVED) {
            log.warn("Skipping compensation: transaction {} is in status {}", transaction.id(), transaction.status());
            processedEvents.markProcessed(eventId, event.sagaId(), EVENT_TYPE);
            return;
        }

        log.info("Starting saga compensation for failed webhook delivery");
        Transaction compensating = transactionRepository.save(
                transaction.withStatus(TransactionStatus.COMPENSATING, transaction.providerReference(), Instant.now()));

        sagaCommandPublisher.enqueueCompensatePayment(new CompensatePaymentCommand(
                event.sagaId(),
                event.transactionId(),
                compensating.clientTransactionId(),
                compensating.providerReference(),
                compensating.amountCents(),
                compensating.currencyCode(),
                event.detail() != null ? event.detail() : "Webhook delivery failed"
        ));
        transactionMetrics.recordCompensationStarted();
        processedEvents.markProcessed(eventId, event.sagaId(), EVENT_TYPE);
    }
}

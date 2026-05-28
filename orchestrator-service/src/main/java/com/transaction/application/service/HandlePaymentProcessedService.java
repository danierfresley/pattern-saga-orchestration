package com.transaction.application.service;

import com.transaction.application.metrics.TransactionMetrics;
import com.transaction.domain.model.Transaction;
import com.transaction.domain.model.TransactionStatus;
import com.transaction.domain.port.out.ProcessedSagaEventRepositoryPort;
import com.transaction.domain.port.out.SagaCommandPublisherPort;
import com.transaction.domain.port.out.TransactionRepository;
import com.transaction.saga.NotifyWebhookCommand;
import com.transaction.saga.PaymentProcessedEvent;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class HandlePaymentProcessedService {

    private static final String EVENT_TYPE = "PaymentProcessedEvent";

    private final TransactionRepository transactionRepository;
    private final ProcessedSagaEventRepositoryPort processedEvents;
    private final SagaCommandPublisherPort sagaCommandPublisher;
    private final TransactionMetrics transactionMetrics;

    public HandlePaymentProcessedService(TransactionRepository transactionRepository,
                                         ProcessedSagaEventRepositoryPort processedEvents,
                                         SagaCommandPublisherPort sagaCommandPublisher,
                                         TransactionMetrics transactionMetrics) {
        this.transactionRepository = transactionRepository;
        this.processedEvents = processedEvents;
        this.sagaCommandPublisher = sagaCommandPublisher;
        this.transactionMetrics = transactionMetrics;
    }

    @Transactional
    public void handle(PaymentProcessedEvent event) {
        String eventId = EVENT_TYPE + ":" + event.transactionId();
        if (processedEvents.existsByEventId(eventId)) {
            return;
        }

        Transaction transaction = transactionRepository.findById(event.transactionId())
                .orElseThrow(() -> new IllegalStateException("Transaction not found: " + event.transactionId()));

        TransactionStatus status = event.approved() ? TransactionStatus.APPROVED : TransactionStatus.REJECTED;
        Transaction updated = transactionRepository.save(transaction.withStatus(
                status,
                event.providerReference(),
                Instant.now()));

        NotifyWebhookCommand notifyCommand = new NotifyWebhookCommand(
                event.sagaId(),
                event.transactionId(),
                event.clientTransactionId(),
                updated.webhookUrl(),
                updated.status().name(),
                updated.providerReference(),
                updated.amountCents(),
                updated.currencyCode()
        );
        sagaCommandPublisher.enqueueNotifyWebhook(notifyCommand);
        processedEvents.markProcessed(eventId, event.sagaId(), EVENT_TYPE);
        transactionMetrics.recordFinalStatus(status, transaction.createdAt());
    }
}

package com.transaction.application.service;

import com.transaction.application.metrics.TransactionMetrics;
import com.transaction.domain.model.Transaction;
import com.transaction.domain.model.TransactionStatus;
import com.transaction.domain.port.out.ProcessedSagaEventRepositoryPort;
import com.transaction.domain.port.out.TransactionRepository;
import com.transaction.saga.PaymentCompensatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class HandlePaymentCompensatedService {

    private static final Logger log = LoggerFactory.getLogger(HandlePaymentCompensatedService.class);
    private static final String EVENT_TYPE = "PaymentCompensatedEvent";

    private final TransactionRepository transactionRepository;
    private final ProcessedSagaEventRepositoryPort processedEvents;
    private final TransactionMetrics transactionMetrics;

    public HandlePaymentCompensatedService(TransactionRepository transactionRepository,
                                           ProcessedSagaEventRepositoryPort processedEvents,
                                           TransactionMetrics transactionMetrics) {
        this.transactionRepository = transactionRepository;
        this.processedEvents = processedEvents;
        this.transactionMetrics = transactionMetrics;
    }

    @Transactional
    public void handle(PaymentCompensatedEvent event) {
        String eventId = EVENT_TYPE + ":" + event.transactionId();
        if (processedEvents.existsByEventId(eventId)) {
            return;
        }

        Transaction transaction = transactionRepository.findById(event.transactionId())
                .orElseThrow(() -> new IllegalStateException("Transaction not found: " + event.transactionId()));

        if (event.compensated()) {
            transactionRepository.save(transaction.withStatus(
                    TransactionStatus.COMPENSATED,
                    event.compensationReference(),
                    Instant.now()));
            transactionMetrics.recordCompensated();
            log.info("Saga compensation completed successfully");
        } else {
            transactionRepository.save(transaction.withStatus(
                    TransactionStatus.FAILED,
                    transaction.providerReference(),
                    Instant.now()));
            transactionMetrics.recordCompensationFailed();
            log.error("Saga compensation failed: {}", event.detail());
        }

        processedEvents.markProcessed(eventId, event.sagaId(), EVENT_TYPE);
    }
}

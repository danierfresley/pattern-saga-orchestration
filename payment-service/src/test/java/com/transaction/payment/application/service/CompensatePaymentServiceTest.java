package com.transaction.payment.application.service;

import com.transaction.payment.domain.port.out.PaymentCompensationEventPublisherPort;
import com.transaction.payment.domain.port.out.ProcessedCompensationCommandRepositoryPort;
import com.transaction.saga.CompensatePaymentCommand;
import com.transaction.saga.PaymentCompensatedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;

class CompensatePaymentServiceTest {

    private RecordingEventPublisher eventPublisher;
    private InMemoryProcessed processed;
    private CompensatePaymentService service;

    @BeforeEach
    void setUp() {
        eventPublisher = new RecordingEventPublisher();
        processed = new InMemoryProcessed();
        service = new CompensatePaymentService(processed, eventPublisher);
    }

    @Test
    void execute_publishesCompensatedEvent() {
        UUID txId = UUID.randomUUID();
        service.execute(new CompensatePaymentCommand(
                txId, txId, "client-1", "REF-1", 5000L, "COP", "webhook failed"));

        assertTrue(eventPublisher.events().get(0).compensated());
    }

    private static final class RecordingEventPublisher implements PaymentCompensationEventPublisherPort {
        private final List<PaymentCompensatedEvent> events = new ArrayList<>();

        @Override
        public void enqueue(PaymentCompensatedEvent event) {
            events.add(event);
        }

        List<PaymentCompensatedEvent> events() {
            return events;
        }
    }

    private static final class InMemoryProcessed implements ProcessedCompensationCommandRepositoryPort {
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

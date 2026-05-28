package com.transaction.payment.application.service;

import com.transaction.payment.domain.model.PaymentRequest;
import com.transaction.payment.domain.port.out.PaymentEventPublisherPort;
import com.transaction.payment.domain.port.out.PaymentProviderPort;
import com.transaction.payment.domain.port.out.ProcessedPaymentCommandRepositoryPort;
import com.transaction.saga.CustomerPayload;
import com.transaction.saga.PaymentProcessedEvent;
import com.transaction.saga.ProcessPaymentCommand;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ProcessPaymentServiceTest {

    private RecordingEventPublisher eventPublisher;
    private InMemoryProcessedCommands processedCommands;
    private ProcessPaymentService service;

    @BeforeEach
    void setUp() {
        eventPublisher = new RecordingEventPublisher();
        processedCommands = new InMemoryProcessedCommands();
        service = new ProcessPaymentService(
                List.of(new StubCardProvider()),
                processedCommands,
                eventPublisher
        );
    }

    @Test
    void execute_publishesApprovedEvent() {
        UUID txId = UUID.randomUUID();
        service.execute(sampleCommand(txId, "CARD"));

        assertEquals(1, eventPublisher.events().size());
        assertEquals(true, eventPublisher.events().get(0).approved());
    }

    @Test
    void execute_unknownMethodPublishesRejectedEvent() {
        UUID txId = UUID.randomUUID();
        service.execute(sampleCommand(txId, "BITCOIN"));

        assertEquals(1, eventPublisher.events().size());
        assertFalse(eventPublisher.events().get(0).approved());
    }

    private ProcessPaymentCommand sampleCommand(UUID txId, String method) {
        return new ProcessPaymentCommand(
                txId, txId, "client-1", 5000L, "COP", "CO", method,
                new CustomerPayload("CC", "123", "+57", "3015558899",
                        "a@b.com", "Juan", null, "Perez", null)
        );
    }

    private static final class StubCardProvider implements PaymentProviderPort {
        @Override
        public boolean supports(String paymentMethodId) {
            return "CARD".equalsIgnoreCase(paymentMethodId);
        }

        @Override
        public ProviderResult process(PaymentRequest request) {
            return ProviderResult.approved("CARD-REF");
        }
    }

    private static final class RecordingEventPublisher implements PaymentEventPublisherPort {
        private final List<PaymentProcessedEvent> events = new ArrayList<>();

        @Override
        public void enqueue(PaymentProcessedEvent event) {
            events.add(event);
        }

        List<PaymentProcessedEvent> events() {
            return events;
        }
    }

    private static final class InMemoryProcessedCommands implements ProcessedPaymentCommandRepositoryPort {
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

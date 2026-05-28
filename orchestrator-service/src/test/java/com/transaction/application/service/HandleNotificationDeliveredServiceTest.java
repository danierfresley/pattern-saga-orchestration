package com.transaction.application.service;

import com.transaction.application.metrics.TransactionMetrics;
import com.transaction.domain.model.Customer;
import com.transaction.domain.model.Transaction;
import com.transaction.domain.model.TransactionStatus;
import com.transaction.domain.port.out.ProcessedSagaEventRepositoryPort;
import com.transaction.domain.port.out.SagaCommandPublisherPort;
import com.transaction.domain.port.out.TransactionRepository;
import com.transaction.saga.CompensatePaymentCommand;
import com.transaction.saga.NotificationDeliveredEvent;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HandleNotificationDeliveredServiceTest {

    private InMemoryTransactionRepository repository;
    private RecordingSagaPublisher sagaPublisher;
    private HandleNotificationDeliveredService service;
    private UUID transactionId;

    @BeforeEach
    void setUp() {
        repository = new InMemoryTransactionRepository();
        sagaPublisher = new RecordingSagaPublisher();
        service = new HandleNotificationDeliveredService(
                repository,
                new InMemoryProcessedEvents(),
                sagaPublisher,
                new TransactionMetrics(new SimpleMeterRegistry()));
        transactionId = UUID.randomUUID();
        repository.seed(sampleTransaction(transactionId, TransactionStatus.APPROVED));
    }

    @Test
    void handle_failedWebhookStartsCompensation() {
        service.handle(new NotificationDeliveredEvent(
                transactionId, transactionId, false, "timeout"));

        assertEquals(TransactionStatus.COMPENSATING, repository.findById(transactionId).orElseThrow().status());
        assertEquals(1, sagaPublisher.compensations().size());
    }

    private static Transaction sampleTransaction(UUID id, TransactionStatus status) {
        Instant now = Instant.now();
        return new Transaction(
                id, "client-1",
                new Customer(UUID.randomUUID(), "CC", "123", "+57", "3001234567",
                        "a@b.com", "Ana", null, "Garcia", null),
                1000L, "COP", "CO", "CARD",
                "https://hook.example.com", "https://redirect.example.com",
                "desc", null, status, "REF-1", now, now, now
        );
    }

    private static final class InMemoryTransactionRepository implements TransactionRepository {
        private final ConcurrentHashMap<UUID, Transaction> store = new ConcurrentHashMap<>();

        void seed(Transaction transaction) {
            store.put(transaction.id(), transaction);
        }

        @Override
        public Transaction save(Transaction transaction) {
            store.put(transaction.id(), transaction);
            return transaction;
        }

        @Override
        public Optional<Transaction> findById(UUID id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public boolean existsByClientTransactionId(String clientTransactionId) {
            return false;
        }
    }

    private static final class InMemoryProcessedEvents implements ProcessedSagaEventRepositoryPort {
        private final List<String> ids = new ArrayList<>();

        @Override
        public boolean existsByEventId(String eventId) {
            return ids.contains(eventId);
        }

        @Override
        public void markProcessed(String eventId, UUID sagaId, String eventType) {
            ids.add(eventId);
        }
    }

    private static final class RecordingSagaPublisher implements SagaCommandPublisherPort {
        private final List<CompensatePaymentCommand> compensations = new ArrayList<>();

        @Override
        public void enqueueProcessPayment(com.transaction.saga.ProcessPaymentCommand command) {
        }

        @Override
        public void enqueueNotifyWebhook(com.transaction.saga.NotifyWebhookCommand command) {
        }

        @Override
        public void enqueueCompensatePayment(CompensatePaymentCommand command) {
            compensations.add(command);
        }

        List<CompensatePaymentCommand> compensations() {
            return compensations;
        }
    }
}

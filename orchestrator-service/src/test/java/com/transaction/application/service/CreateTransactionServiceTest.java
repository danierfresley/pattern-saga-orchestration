package com.transaction.application.service;

import com.transaction.application.ResponseCode;
import com.transaction.domain.exception.TransactionDomainException;
import com.transaction.domain.model.CreateTransactionCommand;
import com.transaction.domain.model.Transaction;
import com.transaction.domain.model.TransactionStatus;
import com.transaction.domain.port.out.SagaCommandPublisherPort;
import com.transaction.domain.port.out.TransactionRepository;
import com.transaction.application.metrics.TransactionMetrics;
import com.transaction.saga.ProcessPaymentCommand;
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
import static org.junit.jupiter.api.Assertions.assertThrows;

class CreateTransactionServiceTest {

    private InMemoryTransactionRepository repository;
    private RecordingSagaPublisher sagaPublisher;
    private CreateTransactionService service;

    @BeforeEach
    void setUp() {
        repository = new InMemoryTransactionRepository();
        sagaPublisher = new RecordingSagaPublisher();
        service = new CreateTransactionService(
                repository, sagaPublisher, method -> true, new TransactionMetrics(new SimpleMeterRegistry()));
    }

    @Test
    void execute_persistsBeforePublishingToKafka() {
        Transaction result = service.execute(sampleCommand());

        assertEquals(2, repository.saved().size());
        assertEquals(TransactionStatus.RECEIVED, repository.saved().get(0).status());
        assertEquals(TransactionStatus.SENT_TO_PROVIDER, result.status());
        assertEquals(1, sagaPublisher.enqueuedPayments().size());
    }

    @Test
    void execute_rejectsDuplicateClientTransactionId() {
        repository.markExisting("client-1");

        TransactionDomainException ex = assertThrows(
                TransactionDomainException.class,
                () -> service.execute(sampleCommand()));

        assertEquals(ResponseCode.DUPLICATE_CLIENT_TRANSACTION, ex.responseCode());
        assertEquals(0, sagaPublisher.enqueuedPayments().size());
    }

    private CreateTransactionCommand sampleCommand() {
        return new CreateTransactionCommand(
                "client-1",
                2500L,
                "COP",
                "CO",
                "CARD",
                "https://example.com/webhook",
                "https://example.com/redirect",
                "Cinema tickets",
                Instant.parse("2026-12-31T23:59:59Z"),
                new CreateTransactionCommand.CustomerData(
                        "CC", "123456789", "+57", "3001234567",
                        "user@example.com", "Ana", null, "Garcia", null
                )
        );
    }

    private static final class InMemoryTransactionRepository implements TransactionRepository {

        private final ConcurrentHashMap<UUID, Transaction> store = new ConcurrentHashMap<>();
        private final List<String> clientIds = new ArrayList<>();
        private final List<Transaction> saved = new ArrayList<>();

        @Override
        public Transaction save(Transaction transaction) {
            store.put(transaction.id(), transaction);
            saved.add(transaction);
            return transaction;
        }

        @Override
        public Optional<Transaction> findById(UUID id) {
            return Optional.ofNullable(store.get(id));
        }

        @Override
        public boolean existsByClientTransactionId(String clientTransactionId) {
            return clientIds.contains(clientTransactionId);
        }

        void markExisting(String clientTransactionId) {
            clientIds.add(clientTransactionId);
        }

        List<Transaction> saved() {
            return saved;
        }
    }

    private static final class RecordingSagaPublisher implements SagaCommandPublisherPort {

        private final List<ProcessPaymentCommand> payments = new ArrayList<>();

        @Override
        public void enqueueProcessPayment(ProcessPaymentCommand command) {
            payments.add(command);
        }

        @Override
        public void enqueueNotifyWebhook(com.transaction.saga.NotifyWebhookCommand command) {
            // not used in this test
        }

        @Override
        public void enqueueCompensatePayment(com.transaction.saga.CompensatePaymentCommand command) {
            // not used in this test
        }

        List<ProcessPaymentCommand> enqueuedPayments() {
            return payments;
        }
    }
}

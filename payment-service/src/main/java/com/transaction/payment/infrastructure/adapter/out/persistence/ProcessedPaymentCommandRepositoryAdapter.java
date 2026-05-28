package com.transaction.payment.infrastructure.adapter.out.persistence;

import com.transaction.payment.domain.port.out.ProcessedPaymentCommandRepositoryPort;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

@Component
public class ProcessedPaymentCommandRepositoryAdapter implements ProcessedPaymentCommandRepositoryPort {

    private final ProcessedPaymentCommandJpaRepository repository;

    public ProcessedPaymentCommandRepositoryAdapter(ProcessedPaymentCommandJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public boolean existsByTransactionId(UUID transactionId) {
        return repository.existsById(transactionId);
    }

    @Override
    public void markProcessed(UUID transactionId) {
        ProcessedPaymentCommandEntity entity = new ProcessedPaymentCommandEntity();
        entity.setTransactionId(transactionId);
        entity.setProcessedAt(Instant.now());
        repository.save(entity);
    }
}

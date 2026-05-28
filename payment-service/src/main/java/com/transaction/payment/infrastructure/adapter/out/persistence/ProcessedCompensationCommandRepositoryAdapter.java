package com.transaction.payment.infrastructure.adapter.out.persistence;

import com.transaction.payment.domain.port.out.ProcessedCompensationCommandRepositoryPort;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

@Component
public class ProcessedCompensationCommandRepositoryAdapter implements ProcessedCompensationCommandRepositoryPort {

    private final ProcessedCompensationCommandJpaRepository repository;

    public ProcessedCompensationCommandRepositoryAdapter(ProcessedCompensationCommandJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public boolean existsByTransactionId(UUID transactionId) {
        return repository.existsById(transactionId);
    }

    @Override
    public void markProcessed(UUID transactionId) {
        ProcessedCompensationCommandEntity entity = new ProcessedCompensationCommandEntity();
        entity.setTransactionId(transactionId);
        entity.setProcessedAt(Instant.now());
        repository.save(entity);
    }
}

package com.transaction.notification.infrastructure.adapter.out.persistence;

import com.transaction.notification.domain.port.out.ProcessedNotificationCommandRepositoryPort;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

@Component
public class ProcessedNotificationCommandRepositoryAdapter implements ProcessedNotificationCommandRepositoryPort {

    private final ProcessedNotificationCommandJpaRepository repository;

    public ProcessedNotificationCommandRepositoryAdapter(ProcessedNotificationCommandJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public boolean existsByTransactionId(UUID transactionId) {
        return repository.existsById(transactionId);
    }

    @Override
    public void markProcessed(UUID transactionId) {
        ProcessedNotificationCommandEntity entity = new ProcessedNotificationCommandEntity();
        entity.setTransactionId(transactionId);
        entity.setProcessedAt(Instant.now());
        repository.save(entity);
    }
}

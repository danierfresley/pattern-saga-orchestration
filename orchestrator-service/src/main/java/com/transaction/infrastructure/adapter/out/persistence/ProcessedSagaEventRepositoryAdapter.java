package com.transaction.infrastructure.adapter.out.persistence;

import com.transaction.domain.port.out.ProcessedSagaEventRepositoryPort;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

@Component
public class ProcessedSagaEventRepositoryAdapter implements ProcessedSagaEventRepositoryPort {

    private final ProcessedSagaEventJpaRepository repository;

    public ProcessedSagaEventRepositoryAdapter(ProcessedSagaEventJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public boolean existsByEventId(String eventId) {
        return repository.existsById(eventId);
    }

    @Override
    public void markProcessed(String eventId, UUID sagaId, String eventType) {
        ProcessedSagaEventEntity entity = new ProcessedSagaEventEntity();
        entity.setEventId(eventId);
        entity.setSagaId(sagaId);
        entity.setEventType(eventType);
        entity.setProcessedAt(Instant.now());
        repository.save(entity);
    }
}

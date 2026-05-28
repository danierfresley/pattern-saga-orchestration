package com.transaction.domain.port.out;

public interface ProcessedSagaEventRepositoryPort {

    boolean existsByEventId(String eventId);

    void markProcessed(String eventId, java.util.UUID sagaId, String eventType);
}

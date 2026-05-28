package com.transaction.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcessedSagaEventJpaRepository extends JpaRepository<ProcessedSagaEventEntity, String> {
}

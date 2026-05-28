package com.transaction.payment.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ProcessedCompensationCommandJpaRepository
        extends JpaRepository<ProcessedCompensationCommandEntity, UUID> {
}

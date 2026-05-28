package com.transaction.notification.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ProcessedNotificationCommandJpaRepository
        extends JpaRepository<ProcessedNotificationCommandEntity, UUID> {
}

package com.transaction.notification.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface OutboxMessageJpaRepository extends JpaRepository<OutboxMessageEntity, UUID> {

    @Query("SELECT o FROM OutboxMessageEntity o WHERE o.publishedAt IS NULL ORDER BY o.createdAt")
    List<OutboxMessageEntity> findUnpublished();
}

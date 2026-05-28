package com.transaction.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface TransactionJpaRepository extends JpaRepository<TransactionEntity, UUID> {

    boolean existsByClientTransactionId(String clientTransactionId);

    @EntityGraph(attributePaths = "customer")
    Optional<TransactionEntity> findWithCustomerById(UUID id);
}

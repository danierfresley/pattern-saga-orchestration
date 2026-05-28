package com.transaction.domain.port.out;

import com.transaction.domain.model.Transaction;

import java.util.Optional;
import java.util.UUID;

public interface TransactionRepository {

    Transaction save(Transaction transaction);

    Optional<Transaction> findById(UUID id);

    boolean existsByClientTransactionId(String clientTransactionId);
}

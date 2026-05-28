package com.transaction.domain.port.in;

import com.transaction.domain.model.Transaction;

import java.util.Optional;
import java.util.UUID;

public interface GetTransactionUseCase {

    Optional<Transaction> findById(UUID transactionId);
}

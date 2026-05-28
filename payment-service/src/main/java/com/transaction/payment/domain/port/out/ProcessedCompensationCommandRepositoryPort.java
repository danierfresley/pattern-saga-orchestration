package com.transaction.payment.domain.port.out;

import java.util.UUID;

public interface ProcessedCompensationCommandRepositoryPort {

    boolean existsByTransactionId(UUID transactionId);

    void markProcessed(UUID transactionId);
}

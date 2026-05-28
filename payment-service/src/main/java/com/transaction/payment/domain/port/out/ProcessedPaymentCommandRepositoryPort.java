package com.transaction.payment.domain.port.out;

import java.util.UUID;

public interface ProcessedPaymentCommandRepositoryPort {

    boolean existsByTransactionId(UUID transactionId);

    void markProcessed(UUID transactionId);
}

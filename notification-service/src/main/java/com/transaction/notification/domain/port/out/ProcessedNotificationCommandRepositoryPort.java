package com.transaction.notification.domain.port.out;

import java.util.UUID;

public interface ProcessedNotificationCommandRepositoryPort {

    boolean existsByTransactionId(UUID transactionId);

    void markProcessed(UUID transactionId);
}

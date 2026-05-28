package com.transaction.saga;

import java.util.UUID;

public record PaymentProcessedEvent(
        UUID sagaId,
        UUID transactionId,
        String clientTransactionId,
        boolean approved,
        String providerReference,
        String failureReason
) {
}

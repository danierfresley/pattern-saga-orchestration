package com.transaction.saga;

import java.util.UUID;

public record PaymentCompensatedEvent(
        UUID sagaId,
        UUID transactionId,
        String clientTransactionId,
        boolean compensated,
        String compensationReference,
        String detail
) {
}

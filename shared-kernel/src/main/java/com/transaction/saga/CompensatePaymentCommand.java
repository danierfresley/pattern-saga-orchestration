package com.transaction.saga;

import java.util.UUID;

public record CompensatePaymentCommand(
        UUID sagaId,
        UUID transactionId,
        String clientTransactionId,
        String providerReference,
        long amountCents,
        String currencyCode,
        String reason
) {
}

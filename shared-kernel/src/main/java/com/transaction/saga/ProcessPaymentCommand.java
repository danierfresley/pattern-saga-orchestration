package com.transaction.saga;

import java.util.UUID;

public record ProcessPaymentCommand(
        UUID sagaId,
        UUID transactionId,
        String clientTransactionId,
        long amountCents,
        String currencyCode,
        String countryCode,
        String paymentMethodId,
        CustomerPayload customer
) {
}

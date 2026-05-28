package com.transaction.saga;

import java.util.UUID;

public record NotifyWebhookCommand(
        UUID sagaId,
        UUID transactionId,
        String clientTransactionId,
        String webhookUrl,
        String status,
        String providerReference,
        long amountCents,
        String currencyCode
) {
}

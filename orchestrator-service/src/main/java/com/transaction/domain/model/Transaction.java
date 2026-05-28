package com.transaction.domain.model;

import java.time.Instant;
import java.util.UUID;

public record Transaction(
        UUID id,
        String clientTransactionId,
        Customer customer,
        long amountCents,
        String currencyCode,
        String countryCode,
        String paymentMethodId,
        String webhookUrl,
        String redirectUrl,
        String description,
        Instant expirationTime,
        TransactionStatus status,
        String providerReference,
        Instant processingDate,
        Instant createdAt,
        Instant updatedAt
) {
    public Transaction withStatus(TransactionStatus newStatus, String providerRef, Instant updated) {
        return new Transaction(
                id, clientTransactionId, customer, amountCents, currencyCode, countryCode,
                paymentMethodId, webhookUrl, redirectUrl, description, expirationTime,
                newStatus, providerRef, processingDate, createdAt, updated
        );
    }
}

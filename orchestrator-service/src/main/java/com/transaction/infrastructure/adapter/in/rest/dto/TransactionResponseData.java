package com.transaction.infrastructure.adapter.in.rest.dto;

import com.transaction.domain.model.Transaction;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

import java.time.Instant;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record TransactionResponseData(
        String transactionId,
        Instant processingDate,
        String clientTransactionId,
        Long amountCents,
        String paymentMethodId,
        String currency,
        String country,
        String description,
        String status,
        String providerReference
) {
    public static TransactionResponseData from(Transaction transaction) {
        return new TransactionResponseData(
                transaction.id().toString(),
                transaction.processingDate(),
                transaction.clientTransactionId(),
                transaction.amountCents(),
                transaction.paymentMethodId(),
                transaction.currencyCode(),
                transaction.countryCode(),
                transaction.description(),
                transaction.status().name(),
                transaction.providerReference()
        );
    }
}

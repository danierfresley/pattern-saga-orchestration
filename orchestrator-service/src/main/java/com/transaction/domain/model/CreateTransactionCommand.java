package com.transaction.domain.model;

import java.time.Instant;

public record CreateTransactionCommand(
        String clientTransactionId,
        long amountCents,
        String currencyCode,
        String countryCode,
        String paymentMethodId,
        String webhookUrl,
        String redirectUrl,
        String description,
        Instant expirationTime,
        CustomerData customer
) {
    public record CustomerData(
            String documentType,
            String documentNumber,
            String countryCallingCode,
            String phoneNumber,
            String email,
            String firstName,
            String secondName,
            String firstSurname,
            String secondSurname
    ) {
    }
}

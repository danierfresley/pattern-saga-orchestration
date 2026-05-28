package com.transaction.payment.domain.model;

import com.transaction.saga.CustomerPayload;
import com.transaction.saga.ProcessPaymentCommand;

import java.util.UUID;

public record PaymentRequest(
        UUID sagaId,
        UUID transactionId,
        String clientTransactionId,
        long amountCents,
        String currencyCode,
        String countryCode,
        String paymentMethodId,
        CustomerPayload customer
) {
    public static PaymentRequest from(ProcessPaymentCommand command) {
        return new PaymentRequest(
                command.sagaId(),
                command.transactionId(),
                command.clientTransactionId(),
                command.amountCents(),
                command.currencyCode(),
                command.countryCode(),
                command.paymentMethodId(),
                command.customer()
        );
    }
}

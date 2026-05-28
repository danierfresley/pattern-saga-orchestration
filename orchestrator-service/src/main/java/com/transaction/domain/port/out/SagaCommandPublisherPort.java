package com.transaction.domain.port.out;

import com.transaction.domain.model.Transaction;
import com.transaction.saga.CompensatePaymentCommand;
import com.transaction.saga.NotifyWebhookCommand;
import com.transaction.saga.ProcessPaymentCommand;

public interface SagaCommandPublisherPort {

    void enqueueProcessPayment(ProcessPaymentCommand command);

    void enqueueNotifyWebhook(NotifyWebhookCommand command);

    void enqueueCompensatePayment(CompensatePaymentCommand command);

    default ProcessPaymentCommand toProcessPaymentCommand(Transaction transaction) {
        return new ProcessPaymentCommand(
                transaction.id(),
                transaction.id(),
                transaction.clientTransactionId(),
                transaction.amountCents(),
                transaction.currencyCode(),
                transaction.countryCode(),
                transaction.paymentMethodId(),
                new com.transaction.saga.CustomerPayload(
                        transaction.customer().documentType(),
                        transaction.customer().documentNumber(),
                        transaction.customer().countryCallingCode(),
                        transaction.customer().phoneNumber(),
                        transaction.customer().email(),
                        transaction.customer().firstName(),
                        transaction.customer().secondName(),
                        transaction.customer().firstSurname(),
                        transaction.customer().secondSurname()
                )
        );
    }
}

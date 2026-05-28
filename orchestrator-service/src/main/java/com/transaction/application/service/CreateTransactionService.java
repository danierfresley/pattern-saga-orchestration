package com.transaction.application.service;

import com.transaction.application.ResponseCode;
import com.transaction.application.metrics.TransactionMetrics;
import com.transaction.domain.exception.TransactionDomainException;
import com.transaction.domain.model.CreateTransactionCommand;
import com.transaction.domain.model.Customer;
import com.transaction.domain.model.Transaction;
import com.transaction.domain.model.TransactionStatus;
import com.transaction.domain.port.in.CreateTransactionUseCase;
import com.transaction.domain.port.out.SagaCommandPublisherPort;
import com.transaction.domain.port.out.SupportedPaymentMethodPort;
import com.transaction.domain.port.out.TransactionRepository;
import com.transaction.observability.SagaCorrelation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
public class CreateTransactionService implements CreateTransactionUseCase {

    private final TransactionRepository transactionRepository;
    private final SagaCommandPublisherPort sagaCommandPublisher;
    private final SupportedPaymentMethodPort supportedPaymentMethods;
    private final TransactionMetrics transactionMetrics;

    public CreateTransactionService(TransactionRepository transactionRepository,
                                    SagaCommandPublisherPort sagaCommandPublisher,
                                    SupportedPaymentMethodPort supportedPaymentMethods,
                                    TransactionMetrics transactionMetrics) {
        this.transactionRepository = transactionRepository;
        this.sagaCommandPublisher = sagaCommandPublisher;
        this.supportedPaymentMethods = supportedPaymentMethods;
        this.transactionMetrics = transactionMetrics;
    }

    @Override
    @Transactional
    public Transaction execute(CreateTransactionCommand command) {
        if (transactionRepository.existsByClientTransactionId(command.clientTransactionId())) {
            throw new TransactionDomainException(
                    ResponseCode.DUPLICATE_CLIENT_TRANSACTION,
                    "client_transaction_id already exists: " + command.clientTransactionId());
        }

        if (!supportedPaymentMethods.isSupported(command.paymentMethodId())) {
            throw new TransactionDomainException(
                    ResponseCode.PAYMENT_METHOD_NOT_FOUND,
                    "No provider registered for payment_method_id: " + command.paymentMethodId());
        }

        Instant now = Instant.now();
        UUID transactionId = UUID.randomUUID();
        SagaCorrelation.set(transactionId, transactionId);
        Customer customer = mapCustomer(UUID.randomUUID(), command.customer());

        Transaction pending = new Transaction(
                transactionId,
                command.clientTransactionId(),
                customer,
                command.amountCents(),
                command.currencyCode().toUpperCase(),
                command.countryCode().toUpperCase(),
                command.paymentMethodId().toUpperCase(),
                command.webhookUrl(),
                command.redirectUrl(),
                command.description(),
                command.expirationTime(),
                TransactionStatus.RECEIVED,
                null,
                now,
                now,
                now
        );

        Transaction stored = transactionRepository.save(pending);
        sagaCommandPublisher.enqueueProcessPayment(sagaCommandPublisher.toProcessPaymentCommand(stored));

        Transaction sent = transactionRepository.save(
                stored.withStatus(TransactionStatus.SENT_TO_PROVIDER, null, Instant.now()));
        transactionMetrics.recordCreated();
        return sent;
    }

    private Customer mapCustomer(UUID id, CreateTransactionCommand.CustomerData data) {
        return new Customer(
                id,
                data.documentType(),
                data.documentNumber(),
                data.countryCallingCode(),
                data.phoneNumber(),
                data.email(),
                data.firstName(),
                data.secondName(),
                data.firstSurname(),
                data.secondSurname()
        );
    }
}

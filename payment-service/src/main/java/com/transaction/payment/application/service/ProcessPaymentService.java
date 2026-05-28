package com.transaction.payment.application.service;

import com.transaction.payment.domain.model.PaymentRequest;
import com.transaction.payment.domain.port.out.PaymentEventPublisherPort;
import com.transaction.payment.domain.port.out.PaymentProviderPort;
import com.transaction.payment.domain.port.out.ProcessedPaymentCommandRepositoryPort;
import com.transaction.saga.PaymentProcessedEvent;
import com.transaction.saga.ProcessPaymentCommand;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ProcessPaymentService {

    private final List<PaymentProviderPort> paymentProviders;
    private final ProcessedPaymentCommandRepositoryPort processedCommands;
    private final PaymentEventPublisherPort eventPublisher;

    public ProcessPaymentService(List<PaymentProviderPort> paymentProviders,
                                 ProcessedPaymentCommandRepositoryPort processedCommands,
                                 PaymentEventPublisherPort eventPublisher) {
        this.paymentProviders = paymentProviders;
        this.processedCommands = processedCommands;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public void execute(ProcessPaymentCommand command) {
        if (processedCommands.existsByTransactionId(command.transactionId())) {
            return;
        }

        PaymentRequest request = PaymentRequest.from(command);
        PaymentProviderPort.ProviderResult result = paymentProviders.stream()
                .filter(p -> p.supports(command.paymentMethodId()))
                .findFirst()
                .map(p -> p.process(request))
                .orElseGet(() -> PaymentProviderPort.ProviderResult.rejected(
                        "No provider for payment_method_id: " + command.paymentMethodId()));

        PaymentProcessedEvent event = new PaymentProcessedEvent(
                command.sagaId(),
                command.transactionId(),
                command.clientTransactionId(),
                result.approved(),
                result.providerReference(),
                result.failureReason()
        );
        eventPublisher.enqueue(event);
        processedCommands.markProcessed(command.transactionId());
    }
}

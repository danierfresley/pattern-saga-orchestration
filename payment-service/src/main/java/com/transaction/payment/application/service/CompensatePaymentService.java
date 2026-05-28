package com.transaction.payment.application.service;

import com.transaction.payment.domain.port.out.PaymentCompensationEventPublisherPort;
import com.transaction.payment.domain.port.out.ProcessedCompensationCommandRepositoryPort;
import com.transaction.saga.CompensatePaymentCommand;
import com.transaction.saga.PaymentCompensatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class CompensatePaymentService {

    private static final Logger log = LoggerFactory.getLogger(CompensatePaymentService.class);

    private final ProcessedCompensationCommandRepositoryPort processedCommands;
    private final PaymentCompensationEventPublisherPort eventPublisher;

    public CompensatePaymentService(ProcessedCompensationCommandRepositoryPort processedCommands,
                                    PaymentCompensationEventPublisherPort eventPublisher) {
        this.processedCommands = processedCommands;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public void execute(CompensatePaymentCommand command) {
        if (processedCommands.existsByTransactionId(command.transactionId())) {
            return;
        }

        log.info("Executing payment compensation for provider reference {}", command.providerReference());
        String compensationRef = "COMP-" + UUID.randomUUID();

        PaymentCompensatedEvent event = new PaymentCompensatedEvent(
                command.sagaId(),
                command.transactionId(),
                command.clientTransactionId(),
                true,
                compensationRef,
                "Payment reversed: " + command.reason()
        );
        eventPublisher.enqueue(event);
        processedCommands.markProcessed(command.transactionId());
    }
}

package com.transaction.payment.domain.port.out;

import com.transaction.saga.PaymentProcessedEvent;

public interface PaymentEventPublisherPort {

    void enqueue(PaymentProcessedEvent event);
}

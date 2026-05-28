package com.transaction.payment.domain.port.out;

import com.transaction.saga.PaymentCompensatedEvent;

public interface PaymentCompensationEventPublisherPort {

    void enqueue(PaymentCompensatedEvent event);
}

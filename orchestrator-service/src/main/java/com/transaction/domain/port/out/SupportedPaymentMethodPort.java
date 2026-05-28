package com.transaction.domain.port.out;

public interface SupportedPaymentMethodPort {

    boolean isSupported(String paymentMethodId);
}

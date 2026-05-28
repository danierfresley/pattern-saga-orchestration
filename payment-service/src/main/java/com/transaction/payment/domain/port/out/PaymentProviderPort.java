package com.transaction.payment.domain.port.out;

import com.transaction.payment.domain.model.PaymentRequest;

public interface PaymentProviderPort {

    boolean supports(String paymentMethodId);

    ProviderResult process(PaymentRequest request);

    record ProviderResult(boolean approved, String providerReference, String failureReason) {
        public static ProviderResult approved(String reference) {
            return new ProviderResult(true, reference, null);
        }

        public static ProviderResult rejected(String reason) {
            return new ProviderResult(false, null, reason);
        }
    }
}

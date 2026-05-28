package com.transaction.payment.infrastructure.adapter.out.provider;

import com.transaction.payment.domain.model.PaymentRequest;
import com.transaction.payment.domain.port.out.PaymentProviderPort;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.UUID;

@Component
public class PsePaymentProviderAdapter implements PaymentProviderPort {

    private static final Set<String> SUPPORTED = Set.of("PSE");

    @Override
    public boolean supports(String paymentMethodId) {
        return SUPPORTED.contains(paymentMethodId.toUpperCase());
    }

    @Override
    public ProviderResult process(PaymentRequest request) {
        if (!"CO".equalsIgnoreCase(request.countryCode())) {
            return ProviderResult.rejected("PSE only available for country CO");
        }
        return ProviderResult.approved("PSE-" + UUID.randomUUID());
    }
}

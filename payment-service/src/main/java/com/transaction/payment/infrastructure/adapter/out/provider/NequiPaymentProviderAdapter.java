package com.transaction.payment.infrastructure.adapter.out.provider;

import com.transaction.payment.domain.model.PaymentRequest;
import com.transaction.payment.domain.port.out.PaymentProviderPort;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.UUID;

@Component
public class NequiPaymentProviderAdapter implements PaymentProviderPort {

    private static final Set<String> SUPPORTED = Set.of("NEQUI");

    @Override
    public boolean supports(String paymentMethodId) {
        return SUPPORTED.contains(paymentMethodId.toUpperCase());
    }

    @Override
    public ProviderResult process(PaymentRequest request) {
        String phone = request.customer().phoneNumber();
        if (phone == null || !phone.matches("\\d{7,15}")) {
            return ProviderResult.rejected("Invalid phone for NEQUI");
        }
        return ProviderResult.approved("NEQUI-" + UUID.randomUUID());
    }
}

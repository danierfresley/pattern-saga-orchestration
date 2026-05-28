package com.transaction.payment.infrastructure.adapter.out.provider;

import com.transaction.payment.domain.model.PaymentRequest;
import com.transaction.payment.domain.port.out.PaymentProviderPort;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.UUID;

@Component
public class CardPaymentProviderAdapter implements PaymentProviderPort {

    private static final Set<String> SUPPORTED = Set.of("CARD", "CREDIT_CARD", "DEBIT_CARD");

    @Override
    public boolean supports(String paymentMethodId) {
        return SUPPORTED.contains(paymentMethodId.toUpperCase());
    }

    @Override
    public ProviderResult process(PaymentRequest request) {
        if (request.amountCents() <= 0) {
            return ProviderResult.rejected("amount_cents must be greater than zero");
        }
        if (request.amountCents() > 50_000_000L) {
            return ProviderResult.rejected("amount exceeds provider limit");
        }
        return ProviderResult.approved("CARD-" + UUID.randomUUID());
    }
}

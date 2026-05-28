package com.transaction.infrastructure.config;

import com.transaction.domain.port.out.SupportedPaymentMethodPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Set;

@Configuration
public class SupportedPaymentMethodConfig {

    private static final Set<String> SUPPORTED = Set.of(
            "CARD", "CREDIT_CARD", "DEBIT_CARD", "PSE", "NEQUI"
    );

    @Bean
    SupportedPaymentMethodPort supportedPaymentMethodPort() {
        return paymentMethodId -> paymentMethodId != null
                && SUPPORTED.contains(paymentMethodId.toUpperCase());
    }
}

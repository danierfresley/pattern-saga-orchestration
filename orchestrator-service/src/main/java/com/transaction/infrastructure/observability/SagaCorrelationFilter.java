package com.transaction.infrastructure.observability;

import com.transaction.observability.SagaCorrelation;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class SagaCorrelationFilter extends OncePerRequestFilter {

    private static final Pattern TRANSACTION_PATH = Pattern.compile(
            "/api/v1/transactions/([0-9a-fA-F-]{36})");

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            extractFromPath(request.getRequestURI()).ifPresent(txId -> SagaCorrelation.set(txId, txId));
            filterChain.doFilter(request, response);
        } finally {
            SagaCorrelation.clear();
        }
    }

    private static java.util.Optional<UUID> extractFromPath(String uri) {
        if (uri == null) {
            return java.util.Optional.empty();
        }
        Matcher matcher = TRANSACTION_PATH.matcher(uri);
        if (matcher.find()) {
            return java.util.Optional.of(UUID.fromString(matcher.group(1)));
        }
        return java.util.Optional.empty();
    }
}

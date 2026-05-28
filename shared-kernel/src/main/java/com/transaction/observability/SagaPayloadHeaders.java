package com.transaction.observability;

import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SagaPayloadHeaders {

    private static final Pattern[] SAGA_ID_PATTERNS = {
            Pattern.compile("\"saga_id\"\\s*:\\s*\"([0-9a-fA-F-]{36})\""),
            Pattern.compile("\"sagaId\"\\s*:\\s*\"([0-9a-fA-F-]{36})\"")
    };
    private static final Pattern[] TRANSACTION_ID_PATTERNS = {
            Pattern.compile("\"transaction_id\"\\s*:\\s*\"([0-9a-fA-F-]{36})\""),
            Pattern.compile("\"transactionId\"\\s*:\\s*\"([0-9a-fA-F-]{36})\"")
    };

    private SagaPayloadHeaders() {
    }

    public static Optional<UUID> extractSagaId(String jsonPayload) {
        return extract(SAGA_ID_PATTERNS, jsonPayload);
    }

    public static Optional<UUID> extractTransactionId(String jsonPayload) {
        return extract(TRANSACTION_ID_PATTERNS, jsonPayload);
    }

    private static Optional<UUID> extract(Pattern[] patterns, String jsonPayload) {
        if (jsonPayload == null) {
            return Optional.empty();
        }
        for (Pattern pattern : patterns) {
            Matcher matcher = pattern.matcher(jsonPayload);
            if (matcher.find()) {
                return Optional.of(UUID.fromString(matcher.group(1)));
            }
        }
        return Optional.empty();
    }
}

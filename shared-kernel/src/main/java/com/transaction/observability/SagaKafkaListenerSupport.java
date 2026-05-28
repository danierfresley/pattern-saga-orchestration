package com.transaction.observability;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

public final class SagaKafkaListenerSupport {

    private SagaKafkaListenerSupport() {
    }

    public static void runWithRecord(ConsumerRecord<?, ?> record, Runnable action) {
        String payload = record.value() != null ? record.value().toString() : null;
        UUID sagaId = headerUuid(record, SagaKafkaHeaders.SAGA_ID)
                .or(() -> SagaPayloadHeaders.extractSagaId(payload))
                .orElse(null);
        UUID transactionId = headerUuid(record, SagaKafkaHeaders.TRANSACTION_ID)
                .or(() -> SagaPayloadHeaders.extractTransactionId(payload))
                .or(() -> Optional.ofNullable(record.key())
                        .map(Object::toString)
                        .flatMap(SagaKafkaListenerSupport::safeUuid))
                .orElse(null);
        SagaCorrelation.runWith(sagaId, transactionId, action);
    }

    private static Optional<UUID> headerUuid(ConsumerRecord<?, ?> record, String name) {
        Header header = record.headers().lastHeader(name);
        if (header == null || header.value() == null) {
            return Optional.empty();
        }
        return safeUuid(new String(header.value(), StandardCharsets.UTF_8));
    }

    private static Optional<UUID> safeUuid(String raw) {
        try {
            return Optional.of(UUID.fromString(raw));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}

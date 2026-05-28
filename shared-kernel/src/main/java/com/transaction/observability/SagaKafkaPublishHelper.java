package com.transaction.observability;

import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.header.internals.RecordHeader;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

public final class SagaKafkaPublishHelper {

    private SagaKafkaPublishHelper() {
    }

    public static ProducerRecord<String, String> toRecord(String topic, String key, String payload) {
        ProducerRecord<String, String> record = new ProducerRecord<>(topic, key, payload);
        UUID sagaId = SagaPayloadHeaders.extractSagaId(payload).orElse(null);
        UUID transactionId = SagaPayloadHeaders.extractTransactionId(payload).orElse(key != null ? parseUuid(key) : null);
        if (sagaId != null) {
            record.headers().add(new RecordHeader(
                    SagaKafkaHeaders.SAGA_ID,
                    sagaId.toString().getBytes(StandardCharsets.UTF_8)));
        }
        if (transactionId != null) {
            record.headers().add(new RecordHeader(
                    SagaKafkaHeaders.TRANSACTION_ID,
                    transactionId.toString().getBytes(StandardCharsets.UTF_8)));
        }
        return record;
    }

    private static UUID parseUuid(String value) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}

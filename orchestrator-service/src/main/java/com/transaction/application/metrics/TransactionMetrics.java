package com.transaction.application.metrics;

import com.transaction.domain.model.TransactionStatus;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeUnit;

@Component
public class TransactionMetrics {

    private final MeterRegistry meterRegistry;

    public TransactionMetrics(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    public void recordCreated() {
        meterRegistry.counter("transactions.created").increment();
    }

    public void recordFinalStatus(TransactionStatus status, Instant sagaStartedAt) {
        if (status == TransactionStatus.APPROVED) {
            meterRegistry.counter("transactions.approved").increment();
        } else if (status == TransactionStatus.REJECTED) {
            meterRegistry.counter("transactions.rejected").increment();
        }
        if (sagaStartedAt != null) {
            long millis = Duration.between(sagaStartedAt, Instant.now()).toMillis();
            Timer.builder("saga.duration")
                    .description("Time from transaction creation to payment completion")
                    .register(meterRegistry)
                    .record(millis, TimeUnit.MILLISECONDS);
        }
    }

    public void recordCompensationStarted() {
        meterRegistry.counter("saga.compensation.started").increment();
    }

    public void recordCompensated() {
        meterRegistry.counter("saga.compensation.completed").increment();
    }

    public void recordCompensationFailed() {
        meterRegistry.counter("saga.compensation.failed").increment();
    }
}

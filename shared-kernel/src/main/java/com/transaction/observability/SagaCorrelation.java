package com.transaction.observability;

import org.slf4j.MDC;

import java.util.UUID;

public final class SagaCorrelation {

    public static final String MDC_SAGA_ID = "saga_id";
    public static final String MDC_TRANSACTION_ID = "transaction_id";

    private SagaCorrelation() {
    }

    public static void set(UUID sagaId, UUID transactionId) {
        if (sagaId != null) {
            MDC.put(MDC_SAGA_ID, sagaId.toString());
        }
        if (transactionId != null) {
            MDC.put(MDC_TRANSACTION_ID, transactionId.toString());
        }
    }

    public static void clear() {
        MDC.remove(MDC_SAGA_ID);
        MDC.remove(MDC_TRANSACTION_ID);
    }

    public static void runWith(UUID sagaId, UUID transactionId, Runnable action) {
        set(sagaId, transactionId);
        try {
            action.run();
        } finally {
            clear();
        }
    }
}

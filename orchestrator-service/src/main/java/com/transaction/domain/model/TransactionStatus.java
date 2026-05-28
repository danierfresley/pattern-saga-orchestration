package com.transaction.domain.model;

public enum TransactionStatus {
    RECEIVED,
    SENT_TO_PROVIDER,
    APPROVED,
    REJECTED,
    COMPENSATING,
    COMPENSATED,
    FAILED
}

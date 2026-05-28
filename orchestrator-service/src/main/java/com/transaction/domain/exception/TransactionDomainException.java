package com.transaction.domain.exception;

public class TransactionDomainException extends RuntimeException {

    private final String responseCode;

    public TransactionDomainException(String responseCode, String message) {
        super(message);
        this.responseCode = responseCode;
    }

    public String responseCode() {
        return responseCode;
    }
}

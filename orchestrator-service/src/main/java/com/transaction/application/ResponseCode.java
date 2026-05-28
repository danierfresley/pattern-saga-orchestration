package com.transaction.application;

public final class ResponseCode {

    public static final String SUCCESS = "000";
    public static final String VALIDATION_ERROR = "001";
    public static final String DUPLICATE_CLIENT_TRANSACTION = "002";
    public static final String PAYMENT_METHOD_NOT_FOUND = "003";
    public static final String PAYMENT_PROVIDER_ERROR = "004";
    public static final String TRANSACTION_NOT_FOUND = "005";
    public static final String INTERNAL_ERROR = "999";

    private ResponseCode() {
    }

    public static String messageFor(String code) {
        return switch (code) {
            case SUCCESS -> "Successful operation";
            case VALIDATION_ERROR -> "Validation error";
            case DUPLICATE_CLIENT_TRANSACTION -> "Duplicate client transaction id";
            case PAYMENT_METHOD_NOT_FOUND -> "Payment method not supported";
            case PAYMENT_PROVIDER_ERROR -> "Payment provider processing error";
            case TRANSACTION_NOT_FOUND -> "Transaction not found";
            case INTERNAL_ERROR -> "Internal server error";
            default -> "Unknown response code";
        };
    }
}

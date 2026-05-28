package com.transaction.saga;

public final class SagaTopics {

    public static final String PAYMENT_COMMANDS = "saga.payment.commands";
    public static final String PAYMENT_EVENTS = "saga.payment.events";
    public static final String NOTIFICATION_COMMANDS = "saga.notification.commands";
    public static final String NOTIFICATION_EVENTS = "saga.notification.events";
    public static final String COMPENSATE_PAYMENT_COMMANDS = "saga.payment.compensate.commands";
    public static final String PAYMENT_COMPENSATED_EVENTS = "saga.payment.compensated.events";

    private SagaTopics() {
    }
}

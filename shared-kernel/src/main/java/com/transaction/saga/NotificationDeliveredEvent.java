package com.transaction.saga;

import java.util.UUID;

public record NotificationDeliveredEvent(
        UUID sagaId,
        UUID transactionId,
        boolean delivered,
        String detail
) {
}

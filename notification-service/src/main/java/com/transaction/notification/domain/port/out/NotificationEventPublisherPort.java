package com.transaction.notification.domain.port.out;

import com.transaction.saga.NotificationDeliveredEvent;

public interface NotificationEventPublisherPort {

    void enqueue(NotificationDeliveredEvent event);
}

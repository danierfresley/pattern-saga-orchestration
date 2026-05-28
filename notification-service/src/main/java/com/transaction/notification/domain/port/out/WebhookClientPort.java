package com.transaction.notification.domain.port.out;

import com.transaction.saga.NotifyWebhookCommand;

public interface WebhookClientPort {

    boolean deliver(NotifyWebhookCommand command);
}

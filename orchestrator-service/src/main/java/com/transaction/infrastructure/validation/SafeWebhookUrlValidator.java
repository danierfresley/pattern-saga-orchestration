package com.transaction.infrastructure.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;

public class SafeWebhookUrlValidator implements ConstraintValidator<SafeWebhookUrl, String> {

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null || value.isBlank()) {
            return true;
        }
        try {
            URI uri = URI.create(value.trim());
            String scheme = uri.getScheme();
            if (scheme == null || (!scheme.equalsIgnoreCase("https") && !scheme.equalsIgnoreCase("http"))) {
                return false;
            }
            String host = uri.getHost();
            if (host == null || host.isBlank()) {
                return false;
            }
            if (isBlockedHost(host)) {
                return false;
            }
            InetAddress address = InetAddress.getByName(host);
            return !address.isLoopbackAddress()
                    && !address.isSiteLocalAddress()
                    && !address.isLinkLocalAddress()
                    && !address.isAnyLocalAddress();
        } catch (IllegalArgumentException | UnknownHostException ex) {
            return false;
        }
    }

    private boolean isBlockedHost(String host) {
        String lower = host.toLowerCase();
        return lower.equals("localhost")
                || lower.endsWith(".localhost")
                || lower.endsWith(".local");
    }
}

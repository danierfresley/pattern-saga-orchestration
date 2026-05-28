package com.transaction.infrastructure.validation;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SafeWebhookUrlValidatorTest {

    private SafeWebhookUrlValidator validator;

    @BeforeEach
    void setUp() {
        validator = new SafeWebhookUrlValidator();
    }

    @Test
    void acceptsPublicHttpsUrl() {
        assertTrue(validator.isValid("https://webhook.site/abc-123", null));
    }

    @Test
    void rejectsLocalhost() {
        assertFalse(validator.isValid("https://localhost/hook", null));
    }

    @Test
    void rejectsPrivateNetworkLiteral() {
        assertFalse(validator.isValid("http://192.168.1.10/hook", null));
    }
}

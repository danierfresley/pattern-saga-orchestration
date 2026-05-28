package com.transaction.infrastructure.adapter.in.rest.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import com.transaction.infrastructure.validation.FutureInstant;
import com.transaction.infrastructure.validation.SafeWebhookUrl;
import org.hibernate.validator.constraints.URL;

import java.time.Instant;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record CreateTransactionRequest(
        @NotBlank @Size(max = 128) String clientTransactionId,
        @NotNull @Positive Long amountCents,
        @NotBlank @Pattern(regexp = "[A-Z]{3}", message = "currency must be ISO 4217 (3 uppercase letters)") String currency,
        @NotBlank @Pattern(regexp = "[A-Z]{2}", message = "country must be ISO 3166-1 alpha-2 (2 uppercase letters)") String country,
        @NotBlank @Size(max = 64) String paymentMethodId,
        @NotBlank @URL @SafeWebhookUrl String webhookUrl,
        @NotBlank @URL String redirectUrl,
        @Size(max = 512) String description,
        @FutureInstant Instant expirationTime,
        @NotNull @Valid CustomerRequest customer
) {
    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record CustomerRequest(
            @NotBlank @Size(max = 16) String documentType,
            @NotBlank @Size(max = 64) @Pattern(regexp = "\\d+", message = "document_number must be numeric") String documentNumber,
            @NotBlank @Pattern(regexp = "\\+?\\d{1,4}") String countryCallingCode,
            @NotBlank @Pattern(regexp = "\\d{7,15}", message = "phone_number must be digits only without country code") String phoneNumber,
            @NotBlank @Email String email,
            @NotBlank @Size(max = 128) String firstName,
            @Size(max = 128) String secondName,
            @NotBlank @Size(max = 128) String firstSurname,
            @Size(max = 128) String secondSurname
    ) {
    }
}

package com.transaction.domain.model;

import java.util.UUID;

public record Customer(
        UUID id,
        String documentType,
        String documentNumber,
        String countryCallingCode,
        String phoneNumber,
        String email,
        String firstName,
        String secondName,
        String firstSurname,
        String secondSurname
) {
}

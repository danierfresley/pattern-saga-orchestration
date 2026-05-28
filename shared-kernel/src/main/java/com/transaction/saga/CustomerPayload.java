package com.transaction.saga;

public record CustomerPayload(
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

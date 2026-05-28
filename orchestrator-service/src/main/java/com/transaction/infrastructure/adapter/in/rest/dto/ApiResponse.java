package com.transaction.infrastructure.adapter.in.rest.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record ApiResponse<T>(
        String responseCode,
        String message,
        T data
) {
    public static <T> ApiResponse<T> of(String responseCode, String message, T data) {
        return new ApiResponse<>(responseCode, message, data);
    }
}

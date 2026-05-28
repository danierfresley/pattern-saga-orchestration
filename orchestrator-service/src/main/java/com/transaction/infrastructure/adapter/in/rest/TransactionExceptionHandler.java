package com.transaction.infrastructure.adapter.in.rest;

import com.transaction.application.ResponseCode;
import com.transaction.domain.exception.TransactionDomainException;
import com.transaction.infrastructure.adapter.in.rest.dto.ApiResponse;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class TransactionExceptionHandler {

    @ExceptionHandler(TransactionDomainException.class)
    public ResponseEntity<ApiResponse<Void>> handleDomain(TransactionDomainException ex) {
        HttpStatus status = mapStatus(ex.responseCode());
        return ResponseEntity.status(status).body(
                ApiResponse.of(ex.responseCode(), ex.getMessage(), null));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleDuplicate(DataIntegrityViolationException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(
                ApiResponse.of(
                        ResponseCode.DUPLICATE_CLIENT_TRANSACTION,
                        ResponseCode.messageFor(ResponseCode.DUPLICATE_CLIENT_TRANSACTION),
                        null));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidation(MethodArgumentNotValidException ex) {
        String detail = ex.getBindingResult().getFieldErrors().stream()
                .map(err -> err.getField() + ": " + err.getDefaultMessage())
                .reduce((a, b) -> a + "; " + b)
                .orElse("Validation failed");
        return ResponseEntity.badRequest().body(
                ApiResponse.of(ResponseCode.VALIDATION_ERROR, detail, null));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleGeneric(Exception ex) {
        return ResponseEntity.internalServerError().body(
                ApiResponse.of(ResponseCode.INTERNAL_ERROR, ResponseCode.messageFor(ResponseCode.INTERNAL_ERROR), null));
    }

    private HttpStatus mapStatus(String code) {
        return switch (code) {
            case ResponseCode.DUPLICATE_CLIENT_TRANSACTION -> HttpStatus.CONFLICT;
            case ResponseCode.PAYMENT_METHOD_NOT_FOUND, ResponseCode.VALIDATION_ERROR -> HttpStatus.BAD_REQUEST;
            case ResponseCode.TRANSACTION_NOT_FOUND -> HttpStatus.NOT_FOUND;
            default -> HttpStatus.UNPROCESSABLE_ENTITY;
        };
    }
}

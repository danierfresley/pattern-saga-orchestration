package com.transaction.infrastructure.adapter.in.rest;

import com.transaction.application.ResponseCode;
import com.transaction.domain.model.CreateTransactionCommand;
import com.transaction.domain.model.Transaction;
import com.transaction.domain.port.in.CreateTransactionUseCase;
import com.transaction.domain.port.in.GetTransactionUseCase;
import com.transaction.infrastructure.adapter.in.rest.dto.ApiResponse;
import com.transaction.infrastructure.adapter.in.rest.dto.CreateTransactionRequest;
import com.transaction.infrastructure.adapter.in.rest.dto.TransactionResponseData;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/transactions")
@Tag(name = "Transactions", description = "Transaction orchestration API (IT-TEST-001)")
public class TransactionController {

    private final CreateTransactionUseCase createTransactionUseCase;
    private final GetTransactionUseCase getTransactionUseCase;

    public TransactionController(CreateTransactionUseCase createTransactionUseCase,
                                 GetTransactionUseCase getTransactionUseCase) {
        this.createTransactionUseCase = createTransactionUseCase;
        this.getTransactionUseCase = getTransactionUseCase;
    }

    @PostMapping
    @Operation(summary = "Execute a transaction", description = "Persists transaction and starts payment saga asynchronously")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Saga started (response_code 000)",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE,
                            schema = @Schema(implementation = ApiResponse.class),
                            examples = @ExampleObject(name = "000", ref = "#/components/examples/response_000"))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "Validation or unsupported payment method (001, 003)",
                    content = @Content(examples = {
                            @ExampleObject(name = "001", ref = "#/components/examples/response_001"),
                            @ExampleObject(name = "003", ref = "#/components/examples/response_003")
                    })),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "Duplicate client_transaction_id (002)",
                    content = @Content(examples = @ExampleObject(ref = "#/components/examples/response_002"))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "500", description = "Internal error (999)",
                    content = @Content(examples = @ExampleObject(ref = "#/components/examples/response_999")))
    })
    public ResponseEntity<ApiResponse<TransactionResponseData>> create(@Valid @RequestBody CreateTransactionRequest request) {
        Transaction transaction = createTransactionUseCase.execute(toCommand(request));
        return ResponseEntity.ok(success(TransactionResponseData.from(transaction)));
    }

    @GetMapping("/{transaction_id}")
    @Operation(summary = "Get transaction by id")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "Transaction found (000)",
                    content = @Content(examples = @ExampleObject(ref = "#/components/examples/response_000"))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "Not found (005)",
                    content = @Content(examples = @ExampleObject(ref = "#/components/examples/response_005")))
    })
    public ResponseEntity<ApiResponse<TransactionResponseData>> get(@PathVariable("transaction_id") UUID transactionId) {
        return getTransactionUseCase.findById(transactionId)
                .map(t -> ResponseEntity.ok(success(TransactionResponseData.from(t))))
                .orElseGet(() -> ResponseEntity.status(404).body(
                        ApiResponse.of(
                                ResponseCode.TRANSACTION_NOT_FOUND,
                                ResponseCode.messageFor(ResponseCode.TRANSACTION_NOT_FOUND),
                                null
                        )));
    }

    private static CreateTransactionCommand toCommand(CreateTransactionRequest request) {
        return new CreateTransactionCommand(
                request.clientTransactionId(),
                request.amountCents(),
                request.currency(),
                request.country(),
                request.paymentMethodId(),
                request.webhookUrl(),
                request.redirectUrl(),
                request.description(),
                request.expirationTime(),
                new CreateTransactionCommand.CustomerData(
                        request.customer().documentType(),
                        request.customer().documentNumber(),
                        request.customer().countryCallingCode(),
                        request.customer().phoneNumber(),
                        request.customer().email(),
                        request.customer().firstName(),
                        request.customer().secondName(),
                        request.customer().firstSurname(),
                        request.customer().secondSurname()
                )
        );
    }

    private static ApiResponse<TransactionResponseData> success(TransactionResponseData data) {
        return ApiResponse.of(ResponseCode.SUCCESS, ResponseCode.messageFor(ResponseCode.SUCCESS), data);
    }
}

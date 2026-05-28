package com.transaction.infrastructure.config;

import com.transaction.application.ResponseCode;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.examples.Example;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.LinkedHashMap;
import java.util.Map;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI transactionOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Transaction Orchestrator API")
                        .description("""
                                IT-TEST-001 — Saga orquestada con Kafka. Campos en snake_case.
                                response_code: 000 éxito | 001 validación | 002 duplicado | 003 método de pago |
                                004 proveedor | 005 no encontrado | 999 interno.
                                """)
                        .version("v1"))
                .components(new io.swagger.v3.oas.models.Components()
                        .examples(responseCodeExamples()));
    }

    private Map<String, Example> responseCodeExamples() {
        Map<String, Example> examples = new LinkedHashMap<>();
        examples.put("response_000", jsonExample(ResponseCode.SUCCESS, ResponseCode.messageFor(ResponseCode.SUCCESS)));
        examples.put("response_001", jsonExample(ResponseCode.VALIDATION_ERROR, ResponseCode.messageFor(ResponseCode.VALIDATION_ERROR)));
        examples.put("response_002", jsonExample(ResponseCode.DUPLICATE_CLIENT_TRANSACTION, ResponseCode.messageFor(ResponseCode.DUPLICATE_CLIENT_TRANSACTION)));
        examples.put("response_003", jsonExample(ResponseCode.PAYMENT_METHOD_NOT_FOUND, ResponseCode.messageFor(ResponseCode.PAYMENT_METHOD_NOT_FOUND)));
        examples.put("response_004", jsonExample(ResponseCode.PAYMENT_PROVIDER_ERROR, ResponseCode.messageFor(ResponseCode.PAYMENT_PROVIDER_ERROR)));
        examples.put("response_005", jsonExample(ResponseCode.TRANSACTION_NOT_FOUND, ResponseCode.messageFor(ResponseCode.TRANSACTION_NOT_FOUND)));
        examples.put("response_999", jsonExample(ResponseCode.INTERNAL_ERROR, ResponseCode.messageFor(ResponseCode.INTERNAL_ERROR)));
        return examples;
    }

    private Example jsonExample(String code, String message) {
        String json = """
                {
                  "response_code": "%s",
                  "message": "%s",
                  "data": null
                }
                """.formatted(code, message);
        return new Example().value(json);
    }
}

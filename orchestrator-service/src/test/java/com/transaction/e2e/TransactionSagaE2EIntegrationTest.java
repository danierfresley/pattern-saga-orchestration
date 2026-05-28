package com.transaction.e2e;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;

import java.time.Duration;

import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("e2e-test")
@Testcontainers(disabledWithoutDocker = true)
class TransactionSagaE2EIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("orchestrator_db")
            .withUsername("app")
            .withPassword("app");

    @Container
    static KafkaContainer kafka = new KafkaContainer("apache/kafka-native:3.9.0");

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void createTransaction_completesSagaToApproved() throws Exception {
        String clientId = "e2e-" + System.currentTimeMillis();
        String body = """
                {
                  "client_transaction_id": "%s",
                  "amount_cents": 50000,
                  "currency": "COP",
                  "country": "CO",
                  "payment_method_id": "CARD",
                  "webhook_url": "https://example.com/hooks/payment",
                  "redirect_url": "https://example.com/payment/return",
                  "customer": {
                    "document_type": "CC",
                    "document_number": "1098765432",
                    "country_calling_code": "+57",
                    "phone_number": "3015558899",
                    "email": "candidato@example.com",
                    "first_name": "Juan",
                    "first_surname": "Perez"
                  }
                }
                """.formatted(clientId);

        MvcResult createResult = mockMvc.perform(post("/api/v1/transactions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.response_code", is("000")))
                .andExpect(jsonPath("$.data.status", is("SENT_TO_PROVIDER")))
                .andReturn();

        JsonNode root = objectMapper.readTree(createResult.getResponse().getContentAsString());
        String transactionId = root.get("data").get("transaction_id").asText();

        await().atMost(Duration.ofSeconds(45))
                .pollInterval(Duration.ofMillis(500))
                .untilAsserted(() -> mockMvc.perform(get("/api/v1/transactions/" + transactionId))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.status", is("APPROVED")))
                        .andExpect(jsonPath("$.data.provider_reference").exists()));
    }
}

package com.hospital.sanjose.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.DefaultUriBuilderFactory;

import com.hospital.sanjose.client.SqlGptClient;
import com.hospital.sanjose.dto.SqlGptRequest;
import com.hospital.sanjose.dto.SqlGptResponse;

class SqlGptServiceTest {
    private static final String ENDPOINT =
            "http://python.test/internal/ai/v1/sqlgpt/consultar";

    @Test
    void sqlRemainsReadableInternallyButIsNotSerializedToClients() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        SqlGptResponse response = new SqlGptResponse(
                "success", "SELECT 1", java.util.List.of("1"),
                java.util.List.of(java.util.List.of(1)), "Un resultado", null);

        String json = mapper.writeValueAsString(response);
        SqlGptResponse parsed = mapper.readValue(
                """
                {"status":"success","sql":"SELECT 1","columnas":["1"],
                 "filas":[[1]],"insights":"Un resultado"}
                """,
                SqlGptResponse.class);

        assertFalse(json.contains("sql"));
        assertFalse(json.contains("SELECT"));
        assertEquals("SELECT 1", parsed.sql());
    }

    @Test
    void returnsAValidSqlGptResponse() {
        RestTemplate restTemplate = testRestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        server.expect(requestTo(ENDPOINT))
                .andRespond(withSuccess("""
                        {"status":"success","sql":"SELECT 1","columnas":["1"],
                         "filas":[[1]],"insights":"Resultado"}
                        """, MediaType.APPLICATION_JSON));

        var response = new SqlGptService(new SqlGptClient(restTemplate, "test-token"))
                .consultar(new SqlGptRequest("Conteo de citas"));

        assertEquals("success", response.status());
        assertEquals("SELECT 1", response.sql());
        server.verify();
    }

    @Test
    void reportsQueriesRejectedByThePythonDomainGuard() {
        RestTemplate restTemplate = testRestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        server.expect(requestTo(ENDPOINT))
                .andRespond(withBadRequest().body("""
                        {"status":"error","mensaje":"Consulta fuera del dominio"}
                        """));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> new SqlGptService(new SqlGptClient(restTemplate, "test-token"))
                        .consultar(new SqlGptRequest("¿Cuál es la capital de Francia?")));

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, exception.getStatusCode());
        server.verify();
    }

    @Test
    void reportsUnavailablePythonServiceWithoutLeakingTransportDetails() {
        RestTemplate restTemplate = testRestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        server.expect(requestTo(ENDPOINT))
                .andRespond(request -> {
                    throw new ResourceAccessException("Connection timed out");
                });

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> new SqlGptService(new SqlGptClient(restTemplate, "test-token"))
                        .consultar(new SqlGptRequest("Conteo de citas")));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exception.getStatusCode());
        assertEquals(
                "El análisis no está disponible temporalmente. Inténtalo más tarde.",
                exception.getReason());
        server.verify();
    }

    @Test
    void reportsMissingServiceConfigurationClearly() {
        SqlGptService service = new SqlGptService(
                new SqlGptClient(new RestTemplate(), " "));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.consultar(new SqlGptRequest("Conteo de citas")));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exception.getStatusCode());
        assertEquals("El análisis no está disponible en este momento.",
                exception.getReason());
    }

    private static RestTemplate testRestTemplate() {
        RestTemplate restTemplate = new RestTemplate();
        restTemplate.setUriTemplateHandler(new DefaultUriBuilderFactory("http://python.test"));
        return restTemplate;
    }
}

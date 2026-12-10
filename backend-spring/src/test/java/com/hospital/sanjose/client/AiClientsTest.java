package com.hospital.sanjose.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.DefaultUriBuilderFactory;

import com.hospital.sanjose.dto.SqlGptRequest;
import com.hospital.sanjose.dto.TriajeAiRequest;

class AiClientsTest {
    @Test
    void sendsAuthenticatedTriageRequestAndMapsPythonResponse() throws Exception {
        RestTemplate restTemplate = testRestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        TriajeAiClient client = new TriajeAiClient(restTemplate, "test-token");

        server.expect(requestTo("http://python.test/internal/ai/v1/triaje"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-AI-Service-Token", "test-token"))
                .andExpect(content().json("""
                        {"mensaje":"Tengo fiebre","historial":""}
                        """))
                .andRespond(withSuccess("""
                        {
                          "status":"success",
                          "respuesta_bot":"Atencion",
                          "orientacion":"Busca una evaluación médica pronto.",
                          "prioridad":"ALTA",
                          "derivacion":"Medicina General",
                          "id_especialidad":8,
                          "confianza":0.5,
                          "sintomas_detectados":["fiebre"],
                          "banderas_rojas":[]
                        }
                        """, MediaType.APPLICATION_JSON));

        var response = client.analizar(new TriajeAiRequest("Tengo fiebre", ""));

        assertEquals("Atencion", response.respuestaBot());
        assertEquals("Busca una evaluación médica pronto.", response.orientacion());
        assertEquals("ALTA", response.prioridad());
        assertEquals(8, response.idEspecialidad());
        assertEquals("fiebre", response.sintomasDetectados().getFirst());
        assertEquals(0.5, response.confianza());
        String json = new ObjectMapper().writeValueAsString(response);
        assertFalse(json.contains("confianza"));
        assertFalse(json.contains("banderas_rojas"));
        server.verify();
    }

    @Test
    void sendsAuthenticatedSqlGptRequestAndMapsResults() {
        RestTemplate restTemplate = testRestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        SqlGptClient client = new SqlGptClient(restTemplate, "test-token");

        server.expect(requestTo("http://python.test/internal/ai/v1/sqlgpt/consultar"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("X-AI-Service-Token", "test-token"))
                .andExpect(content().json("{\"pregunta\":\"Conteo de citas\"}"))
                .andRespond(withSuccess("""
                        {
                          "status":"success",
                          "sql":"SELECT COUNT(*)",
                          "columnas":["total"],
                          "filas":[[3]],
                          "insights":"Tres citas."
                        }
                        """, MediaType.APPLICATION_JSON));

        var response = client.consultar(new SqlGptRequest("Conteo de citas"));

        assertEquals("success", response.status());
        assertEquals("SELECT COUNT(*)", response.sql());
        assertEquals("Tres citas.", response.insights());
        assertTrue(response.filas().getFirst().getFirst() instanceof Number);
        server.verify();
    }

    @Test
    void failsClearlyWhenServiceTokenIsNotConfigured() {
        TriajeAiClient client = new TriajeAiClient(new RestTemplate(), " ");

        IllegalStateException error = assertThrows(
                IllegalStateException.class,
                () -> client.analizar(new TriajeAiRequest("Tengo fiebre", "")));

        assertTrue(error.getMessage().contains("AI_SERVICE_TOKEN"));
    }

    @Test
    void reportsPythonTimeoutAsAClientFailure() {
        RestTemplate restTemplate = testRestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        TriajeAiClient client = new TriajeAiClient(restTemplate, "test-token");
        server.expect(requestTo("http://python.test/internal/ai/v1/triaje"))
                .andRespond(withException(new java.io.IOException("Connection timed out")));

        assertThrows(
                RestClientException.class,
                () -> client.analizar(new TriajeAiRequest("Tengo fiebre", "")));
        server.verify();
    }

    @Test
    void rejectsMalformedPythonJson() {
        RestTemplate restTemplate = testRestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        TriajeAiClient client = new TriajeAiClient(restTemplate, "test-token");
        server.expect(requestTo("http://python.test/internal/ai/v1/triaje"))
                .andRespond(withSuccess("{invalid-json", MediaType.APPLICATION_JSON));

        assertThrows(
                RestClientException.class,
                () -> client.analizar(new TriajeAiRequest("Tengo fiebre", "")));
        server.verify();
    }

    private static RestTemplate testRestTemplate() {
        RestTemplate restTemplate = new RestTemplate();
        restTemplate.setUriTemplateHandler(new DefaultUriBuilderFactory("http://python.test"));
        return restTemplate;
    }
}

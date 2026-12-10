package com.hospital.sanjose.client;

import java.util.List;

import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import com.hospital.sanjose.dto.TriajeAiRequest;
import com.hospital.sanjose.dto.TriajeAiResponse;

public class TriajeAiClient {
    private static final String SERVICE_TOKEN_HEADER = "X-AI-Service-Token";

    private final RestTemplate restTemplate;
    private final String serviceToken;

    public TriajeAiClient(RestTemplate restTemplate, String serviceToken) {
        this.restTemplate = restTemplate;
        this.serviceToken = serviceToken;
    }

    public TriajeAiResponse analizar(TriajeAiRequest request) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set(SERVICE_TOKEN_HEADER, requireToken());
        TriajeAiResponse response = restTemplate.exchange(
                        "/internal/ai/v1/triaje",
                        HttpMethod.POST,
                        new HttpEntity<>(request, headers),
                        TriajeAiResponse.class)
                .getBody();
        if (response == null
                || !"success".equalsIgnoreCase(response.status())
                || response.respuestaBot() == null || response.respuestaBot().isBlank()
                || response.orientacion() == null || response.orientacion().isBlank()
                || response.prioridad() == null
                || !List.of("BAJA", "MEDIA", "ALTA", "CRITICA")
                        .contains(response.prioridad().toUpperCase(java.util.Locale.ROOT))
                || response.derivacion() == null || response.derivacion().isBlank()
                || response.idEspecialidad() == null || response.idEspecialidad() < 1) {
            throw new RestClientException(
                    "El servicio Python de triaje devolvió una respuesta incompleta.");
        }
        return response;
    }

    private String requireToken() {
        if (serviceToken == null || serviceToken.isBlank()) {
            throw new IllegalStateException("Configura AI_SERVICE_TOKEN para llamar al servicio Python.");
        }
        return serviceToken;
    }
}

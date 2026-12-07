package com.hospital.sanjose.client;

import java.util.Objects;

import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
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
        return Objects.requireNonNull(response, "El servicio Python devolvio una respuesta vacia.");
    }

    private String requireToken() {
        if (serviceToken == null || serviceToken.isBlank()) {
            throw new IllegalStateException("Configura AI_SERVICE_TOKEN para llamar al servicio Python.");
        }
        return serviceToken;
    }
}

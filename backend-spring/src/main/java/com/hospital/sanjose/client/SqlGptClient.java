package com.hospital.sanjose.client;

import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import com.hospital.sanjose.dto.SqlGptRequest;
import com.hospital.sanjose.dto.SqlGptResponse;

public class SqlGptClient {
    private static final String SERVICE_TOKEN_HEADER = "X-AI-Service-Token";

    private final RestTemplate restTemplate;
    private final String serviceToken;

    public SqlGptClient(RestTemplate restTemplate, String serviceToken) {
        this.restTemplate = restTemplate;
        this.serviceToken = serviceToken;
    }

    public SqlGptResponse consultar(SqlGptRequest request) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set(SERVICE_TOKEN_HEADER, requireToken());
        SqlGptResponse response = restTemplate.exchange(
                        "/internal/ai/v1/sqlgpt/consultar",
                        HttpMethod.POST,
                        new HttpEntity<>(request, headers),
                        SqlGptResponse.class)
                .getBody();
        if (response == null) {
            throw new RestClientException("El servicio Python devolvió una respuesta vacía.");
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

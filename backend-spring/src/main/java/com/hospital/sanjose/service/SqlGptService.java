package com.hospital.sanjose.service;

import jakarta.validation.Valid;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import com.hospital.sanjose.client.SqlGptClient;
import com.hospital.sanjose.dto.SqlGptRequest;
import com.hospital.sanjose.dto.SqlGptResponse;

@Service
@Validated
public class SqlGptService {
    private static final Logger LOGGER = LoggerFactory.getLogger(SqlGptService.class);
    private final SqlGptClient client;

    public SqlGptService(SqlGptClient client) {
        this.client = client;
    }

    @PreAuthorize("hasRole('ADMIN')")
    public SqlGptResponse consultar(@Valid SqlGptRequest request) {
        SqlGptResponse response;
        try {
            response = client.consultar(request);
        } catch (HttpClientErrorException.BadRequest exception) {
            LOGGER.warn("SQL-GPT rechazó una consulta por dominio o validación.");
            throw new ResponseStatusException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "No puedo responder esa pregunta usando los datos del hospital.");
        } catch (IllegalStateException exception) {
            LOGGER.error("El cliente SQL-GPT no está configurado correctamente.", exception);
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "El análisis no está disponible en este momento.");
        } catch (RestClientException exception) {
            LOGGER.error("No se pudo completar la consulta al servicio SQL-GPT.", exception);
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "El análisis no está disponible temporalmente. Inténtalo más tarde.");
        }

        if (!"success".equalsIgnoreCase(response.status())) {
            LOGGER.warn("SQL-GPT devolvió una respuesta de error.");
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "No fue posible generar el análisis. Inténtalo de nuevo.");
        }
        return response;
    }
}

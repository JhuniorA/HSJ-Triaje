package com.hospital.sanjose.dto;

import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonProperty;

public record TriajeHistorialResponse(
        Integer id,
        String transcripcion,
        @JsonProperty("sintomas_clave") String sintomasClave,
        String prioridad,
        String derivacion,
        @JsonProperty("fecha_interaccion") LocalDateTime fechaInteraccion) {}

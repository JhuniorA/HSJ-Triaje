package com.hospital.sanjose.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record TriajeGuardadoResponse(
        @JsonProperty("id_triaje") Integer idTriaje,
        String mensaje) {}

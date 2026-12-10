package com.hospital.sanjose.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

public record SqlGptResponse(
        String status,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String sql,
        List<String> columnas,
        List<List<Object>> filas,
        String insights,
        String mensaje) {}

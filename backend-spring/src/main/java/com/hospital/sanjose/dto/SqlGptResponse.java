package com.hospital.sanjose.dto;

import java.util.List;

public record SqlGptResponse(
        String status,
        String sql,
        List<String> columnas,
        List<List<Object>> filas,
        String insights,
        String mensaje) {}

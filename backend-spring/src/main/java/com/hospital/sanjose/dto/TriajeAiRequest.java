package com.hospital.sanjose.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TriajeAiRequest(
        @NotBlank @Size(max = 5000) String mensaje,
        @Size(max = 5000) String historial) {}

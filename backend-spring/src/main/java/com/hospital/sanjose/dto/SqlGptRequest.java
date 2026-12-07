package com.hospital.sanjose.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SqlGptRequest(
        @NotBlank @Size(max = 2000) String pregunta) {}

package com.hospital.sanjose.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CambiarContrasenaRequest(
        @NotBlank String contrasenaActual,
        @NotBlank @Size(min = 6, max = 128) String contrasenaNueva,
        @NotBlank String confirmarContrasena) {}

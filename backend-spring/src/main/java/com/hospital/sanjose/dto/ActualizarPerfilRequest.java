package com.hospital.sanjose.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ActualizarPerfilRequest(
        @NotBlank @Size(max = 100) String nombres,
        @NotBlank @Size(max = 100) String apellidos,
        @NotBlank @Email @Size(max = 120) String correo,
        @Size(max = 20) String telefono,
        @Size(max = 200) String direccion,
        @Size(max = 50) String numeroSeguro) {}

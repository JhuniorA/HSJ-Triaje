package com.hospital.sanjose.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PasswordRecoveryRequest(
        @NotBlank @Email String correo,
        @NotBlank String token,
        @NotBlank @Size(min = 6, max = 128) String nuevaContrasena,
        @NotBlank String confirmarContrasena) {}

package com.hospital.sanjose.dto;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;

public record RegistroPacienteRequest(
        @NotBlank @Size(max = 100) String nombres,
        @NotBlank @Size(max = 100) String apellidos,
        @NotBlank @Email @Size(max = 120) String correo,
        @NotBlank @Size(min = 6, max = 72) String clave,
        @NotBlank @Size(max = 72) String confirmarClave,
        @Size(max = 20) String telefono,
        @NotBlank @Size(max = 15) String dni,
        @NotNull @Past @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate fechaNacimiento,
        @NotBlank @jakarta.validation.constraints.Pattern(regexp = "MASCULINO|FEMENINO|OTRO")
        String sexo,
        @NotBlank @Size(max = 200) String direccion,
        @NotBlank @jakarta.validation.constraints.Pattern(regexp = "SIS|PARTICULAR")
        String tipoSeguro,
        @Size(max = 50) String nroSeguro) {}

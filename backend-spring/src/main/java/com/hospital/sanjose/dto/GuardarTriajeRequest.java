package com.hospital.sanjose.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record GuardarTriajeRequest(
        @NotBlank @Size(max = 100000) String transcripcion,
        @JsonProperty("sintomas_clave") @Size(max = 500) String sintomasClave,
        @NotBlank @Pattern(regexp = "BAJA|MEDIA|ALTA|CRITICA") String prioridad,
        @NotBlank @Size(max = 100) String derivacion) {}

package com.hospital.sanjose.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

public record TriajeAiResponse(
        String status,
        @JsonProperty("respuesta_bot") String respuestaBot,
        String orientacion,
        String prioridad,
        String derivacion,
        @JsonProperty("id_especialidad") Integer idEspecialidad,
        @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) double confianza,
        @JsonProperty("sintomas_detectados") List<String> sintomasDetectados,
        @JsonProperty(
                value = "banderas_rojas",
                access = JsonProperty.Access.WRITE_ONLY) List<String> banderasRojas) {}

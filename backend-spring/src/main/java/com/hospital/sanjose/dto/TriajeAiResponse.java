package com.hospital.sanjose.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

public record TriajeAiResponse(
        String status,
        @JsonProperty("respuesta_bot") String respuestaBot,
        String prioridad,
        String derivacion,
        @JsonProperty("id_especialidad") Integer idEspecialidad,
        double confianza,
        @JsonProperty("sintomas_detectados") List<String> sintomasDetectados,
        @JsonProperty("banderas_rojas") List<String> banderasRojas) {}

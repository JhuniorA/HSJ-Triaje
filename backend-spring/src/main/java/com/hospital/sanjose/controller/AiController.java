package com.hospital.sanjose.controller;

import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;

import jakarta.validation.Valid;

import com.hospital.sanjose.dto.GuardarTriajeRequest;
import com.hospital.sanjose.dto.SqlGptRequest;
import com.hospital.sanjose.dto.SqlGptResponse;
import com.hospital.sanjose.dto.TriajeAiRequest;
import com.hospital.sanjose.dto.TriajeAiResponse;
import com.hospital.sanjose.dto.TriajeGuardadoResponse;
import com.hospital.sanjose.dto.TriajeHistorialResponse;
import com.hospital.sanjose.security.UsuarioUserDetails;
import com.hospital.sanjose.service.SqlGptService;
import com.hospital.sanjose.service.TriajeAiService;

@RestController
@RequestMapping("/api/ia")
public class AiController {
    private final TriajeAiService triajeService;
    private final SqlGptService sqlGptService;

    public AiController(TriajeAiService triajeService, SqlGptService sqlGptService) {
        this.triajeService = triajeService;
        this.sqlGptService = sqlGptService;
    }

    @PostMapping("/triaje")
    public TriajeAiResponse analizarTriaje(@Valid @RequestBody TriajeAiRequest request) {
        return triajeService.analizar(request);
    }

    @PostMapping("/triaje/guardar")
    @ResponseStatus(HttpStatus.CREATED)
    public TriajeGuardadoResponse guardarTriaje(
            @AuthenticationPrincipal UsuarioUserDetails usuario,
            @Valid @RequestBody GuardarTriajeRequest request) {
        return triajeService.guardar(usuario.id(), request);
    }

    @GetMapping("/triaje/historial")
    public Page<TriajeHistorialResponse> historialTriaje(
            @AuthenticationPrincipal UsuarioUserDetails usuario,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return triajeService.historial(usuario.id(), page, size);
    }

    @PostMapping("/sqlgpt/consultar")
    public SqlGptResponse consultarSqlGpt(@Valid @RequestBody SqlGptRequest request) {
        return sqlGptService.consultar(request);
    }
}

package com.hospital.sanjose.controller;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import com.hospital.sanjose.dto.TriajeAiRequest;

@RestController
public class SecurityTestController {
    @PostMapping("/api/ia/triaje")
    public String triage(@Valid @RequestBody TriajeAiRequest request) {
        return "ok";
    }

    @GetMapping("/admin/sqlgpt")
    public String adminPage() {
        return "admin";
    }

    @GetMapping("/doctor/agenda")
    public String doctorPage() {
        return "doctor";
    }

    @GetMapping("/paciente/historial")
    public String patientPage() {
        return "patient";
    }

    @GetMapping("/sqlgpt/consultar")
    public String sqlGpt() {
        return "sqlgpt";
    }

    @GetMapping("/api/ia/sqlgpt/consultar")
    public String sqlGptApi() {
        return "sqlgpt-api";
    }

    @GetMapping("/api/ai/other")
    public String otherAiApi() {
        return "ai-api";
    }

    @GetMapping("/api/controlled-error")
    public String controlledError() {
        throw new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "El análisis no está disponible temporalmente. Inténtalo más tarde.");
    }
}

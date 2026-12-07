package com.hospital.sanjose.controller;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseBody;

import jakarta.validation.Valid;

import com.hospital.sanjose.dto.SqlGptRequest;
import com.hospital.sanjose.dto.SqlGptResponse;
import com.hospital.sanjose.security.UsuarioUserDetails;
import com.hospital.sanjose.service.AuditoriaService;
import com.hospital.sanjose.service.SqlGptService;

@Controller
@PreAuthorize("hasRole('ADMIN')")
public class SqlGptPageController {
    private final SqlGptService sqlGpt;
    private final AuditoriaService auditoria;

    public SqlGptPageController(SqlGptService sqlGpt, AuditoriaService auditoria) {
        this.sqlGpt = sqlGpt;
        this.auditoria = auditoria;
    }

    @GetMapping("/admin/sqlgpt")
    public String pagina() {
        return "admin/sqlgpt";
    }

    @PostMapping("/admin/sqlgpt/consultar")
    @ResponseBody
    public SqlGptResponse consultar(
            @Valid @RequestBody SqlGptRequest request,
            @AuthenticationPrincipal UsuarioUserDetails usuario,
            HttpServletRequest httpRequest) {
        SqlGptResponse response = sqlGpt.consultar(request);
            if ("success".equals(response.status())) {
                String pregunta = request.pregunta().trim();
                auditoria.registrar(
                        "SQLGPT_CONSULTA",
                        usuario.id(),
                        "Pregunta: " + pregunta.substring(0, Math.min(200, pregunta.length())),
                        httpRequest.getRemoteAddr());
            }
        return response;
    }
}

package com.hospital.sanjose.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.hospital.sanjose.security.UsuarioUserDetails;
import com.hospital.sanjose.service.CitasService;
import com.hospital.sanjose.service.HistorialPacienteService;
import com.hospital.sanjose.service.TriajeAiService;

@Controller
public class PacientePageController {
    private final CitasService citas;
    private final HistorialPacienteService historial;
    private final TriajeAiService triajes;

    public PacientePageController(
            CitasService citas,
            HistorialPacienteService historial,
            TriajeAiService triajes) {
        this.citas = citas;
        this.historial = historial;
        this.triajes = triajes;
    }

    @GetMapping("/historial")
    @PreAuthorize("hasRole('PACIENTE')")
    public String historial(@AuthenticationPrincipal UsuarioUserDetails usuario, Model model) {
        model.addAttribute("citas", citas.citasPaciente(usuario.id()));
        model.addAttribute("atenciones", historial.atenciones(usuario.id()));
        model.addAttribute("triajes", triajes.historial(usuario.id(), 0, 50).getContent());
        return "paciente/historial";
    }

    @GetMapping("/chatbot")
    @PreAuthorize("hasRole('PACIENTE')")
    public String chatbot() {
        return "paciente/chatbot";
    }
}

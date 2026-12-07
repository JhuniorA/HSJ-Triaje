package com.hospital.sanjose.controller;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.security.access.prepost.PreAuthorize;

import com.hospital.sanjose.security.UsuarioUserDetails;

@Controller
public class PageController {
    @GetMapping("/")
    public String home(Authentication authentication, Model model) {
        if (authentication != null
                && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof UsuarioUserDetails usuario) {
            model.addAttribute("nombreUsuario", usuario.nombres());
            model.addAttribute("rolUsuario", usuario.rol());
            model.addAttribute("rutaPanel", switch (usuario.rol()) {
                case "PACIENTE" -> "/mis-citas";
                case "MEDICO" -> "/doctor/agenda";
                case "ADMIN" -> "/admin/auditoria";
                default -> "/";
            });
        }
        return "public/index";
    }

    @GetMapping("/login")
    public String login() {
        return "public/login";
    }

    @GetMapping("/dashboard/paciente")
    @PreAuthorize("hasRole('PACIENTE')")
    public String patientDashboard() {
        return "redirect:/mis-citas";
    }

    @GetMapping("/dashboard/medico")
    @PreAuthorize("hasRole('MEDICO')")
    public String doctorDashboard() {
        return "redirect:/doctor/agenda";
    }
}

package com.hospital.sanjose.controller;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import jakarta.servlet.http.HttpServletRequest;

import com.hospital.sanjose.security.UsuarioUserDetails;

@ControllerAdvice(annotations = Controller.class)
public class PageModelAdvice {
    @ModelAttribute
    public void addCurrentUser(
            Authentication authentication, HttpServletRequest request, Model model) {
        model.addAttribute("requestUri", request.getRequestURI());
        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof UsuarioUserDetails usuario)) {
            return;
        }

        model.addAttribute("nombreUsuario", usuario.nombres());
        model.addAttribute("rolUsuario", usuario.rol());
        model.addAttribute("rutaPanel", switch (usuario.rol()) {
            case "PACIENTE" -> "/dashboard/paciente";
            case "MEDICO", "DOCTOR" -> "/dashboard/medico";
            case "ADMIN" -> "/dashboard/admin";
            default -> "/";
        });
    }
}

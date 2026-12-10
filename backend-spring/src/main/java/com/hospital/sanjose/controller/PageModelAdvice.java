package com.hospital.sanjose.controller;

import org.springframework.security.core.Authentication;
import org.springframework.security.web.csrf.CsrfToken;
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
        String requestUri = request.getRequestURI();
        String contextPath = request.getContextPath();
        String requestPath = requestUri.startsWith(contextPath)
                ? requestUri.substring(contextPath.length())
                : requestUri;
        model.addAttribute("requestUri", requestPath);
        if (requiresFormCsrfToken(requestPath)) {
            Object token = request.getAttribute(CsrfToken.class.getName());
            if (token instanceof CsrfToken csrfToken) {
                csrfToken.getToken();
            }
        }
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

    private static boolean requiresFormCsrfToken(String requestUri) {
        return requestUri.equals("/registro")
                || requestUri.equals("/verificar_codigo")
                || requestUri.equals("/nueva-password")
                || requestUri.equals("/nueva_password")
                || requestUri.startsWith("/admin/")
                || requestUri.equals("/reservar")
                || requestUri.equals("/mis-citas")
                || requestUri.startsWith("/doctor/atender/")
                || requestUri.equals("/perfil");
    }
}

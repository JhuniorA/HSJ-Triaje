package com.hospital.sanjose.controller;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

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

}

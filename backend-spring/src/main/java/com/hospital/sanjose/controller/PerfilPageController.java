package com.hospital.sanjose.controller;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class PerfilPageController {
    @GetMapping("/perfil")
    @PreAuthorize("isAuthenticated()")
    public String perfil() {
        return "perfil/perfil";
    }
}

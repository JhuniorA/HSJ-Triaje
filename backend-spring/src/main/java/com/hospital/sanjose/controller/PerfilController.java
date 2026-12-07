package com.hospital.sanjose.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.hospital.sanjose.dto.ActualizarPerfilRequest;
import com.hospital.sanjose.dto.CambiarContrasenaRequest;
import com.hospital.sanjose.dto.PerfilResponse;
import com.hospital.sanjose.security.UsuarioUserDetails;
import com.hospital.sanjose.service.PerfilService;

@RestController
@RequestMapping("/api/perfil")
public class PerfilController {
    private final PerfilService perfilService;
    private final SecurityContextRepository contextRepository;

    public PerfilController(
            PerfilService perfilService,
            SecurityContextRepository contextRepository) {
        this.perfilService = perfilService;
        this.contextRepository = contextRepository;
    }

    @GetMapping
    public PerfilResponse obtener(Authentication authentication) {
        return perfilService.obtener(usuario(authentication).id());
    }

    @PutMapping
    public ResponseEntity<PerfilResponse> actualizar(
            @Valid @RequestBody ActualizarPerfilRequest request,
            Authentication authentication,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        UsuarioUserDetails actualizado = perfilService.actualizar(
                usuario(authentication).id(), request);
        actualizarSesion(actualizado, httpRequest, httpResponse);
        return ResponseEntity.ok(perfilService.obtener(actualizado.id()));
    }

    @PutMapping("/password")
    public ResponseEntity<Void> cambiarContrasena(
            @Valid @RequestBody CambiarContrasenaRequest request,
            Authentication authentication) {
        perfilService.cambiarContrasena(usuario(authentication).id(), request);
        return ResponseEntity.noContent().build();
    }

    private void actualizarSesion(
            UsuarioUserDetails usuario,
            HttpServletRequest request,
            HttpServletResponse response) {
        Authentication actualizada = UsernamePasswordAuthenticationToken.authenticated(
                usuario, null, usuario.getAuthorities());
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(actualizada);
        SecurityContextHolder.setContext(context);
        contextRepository.saveContext(context, request, response);
    }

    private static UsuarioUserDetails usuario(Authentication authentication) {
        return (UsuarioUserDetails) authentication.getPrincipal();
    }
}

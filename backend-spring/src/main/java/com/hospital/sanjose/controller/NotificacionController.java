package com.hospital.sanjose.controller;

import java.util.List;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.hospital.sanjose.security.UsuarioUserDetails;
import com.hospital.sanjose.service.NotificacionService;
import com.hospital.sanjose.service.NotificacionService.NotificacionResponse;

@RestController
@RequestMapping("/api/notificaciones")
public class NotificacionController {
    private final NotificacionService service;

    public NotificacionController(NotificacionService service) {
        this.service = service;
    }

    @GetMapping("/count")
    public CountResponse contar(@AuthenticationPrincipal UsuarioUserDetails usuario) {
        return new CountResponse(service.contarNoLeidas(usuario.id()));
    }

    @GetMapping("/lista")
    public ListaResponse listar(@AuthenticationPrincipal UsuarioUserDetails usuario) {
        return new ListaResponse(service.listarRecientes(usuario.id()));
    }

    @PostMapping("/leer/{id}")
    public ActionResponse marcarLeida(
            @PathVariable Integer id,
            @AuthenticationPrincipal UsuarioUserDetails usuario) {
        service.marcarLeida(id, usuario.id());
        return new ActionResponse(true);
    }

    @PostMapping("/leer_todas")
    public ActionResponse marcarTodas(
            @AuthenticationPrincipal UsuarioUserDetails usuario) {
        service.marcarTodasLeidas(usuario.id());
        return new ActionResponse(true);
    }

    public record CountResponse(long count) {}
    public record ListaResponse(List<NotificacionResponse> notificaciones) {}
    public record ActionResponse(boolean ok) {}
}

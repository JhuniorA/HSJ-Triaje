package com.hospital.sanjose.controller;

import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.hospital.sanjose.service.AuditoriaService;

@Controller
public class AuditoriaController {
    private final AuditoriaService service;

    public AuditoriaController(AuditoriaService service) {
        this.service = service;
    }

    @GetMapping("/admin/auditoria")
    @PreAuthorize("hasRole('ADMIN')")
    public String mostrar(
            @RequestParam(required = false) String accion,
            @RequestParam(required = false) String usuario,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            Model model) {
        var auditoria = service.consultar(accion, usuario, fecha);
        model.addAttribute("auditoria", auditoria);
        model.addAttribute("logs", auditoria.logs().stream()
                .map(log -> new Object[] {
                        log.id(), log.fecha(), log.accion(), log.usuario(),
                        log.rol(), log.ip(), log.detalle()
                }).toList());
        model.addAttribute("total", auditoria.total());
        model.addAttribute("hoy", auditoria.hoy());
        model.addAttribute("top_acciones", auditoria.topAcciones().stream()
                .map(accionItem -> new Object[] {accionItem.accion(), accionItem.total()})
                .toList());
        model.addAttribute("filtro_accion", auditoria.filtroAccion());
        model.addAttribute("filtro_usuario", auditoria.filtroUsuario());
        model.addAttribute("filtro_fecha", auditoria.filtroFecha());
        return "admin/auditoria";
    }
}

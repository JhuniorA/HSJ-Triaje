package com.hospital.sanjose.controller;

import java.util.List;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.hospital.sanjose.security.UsuarioUserDetails;
import com.hospital.sanjose.service.CitasService;
import com.hospital.sanjose.service.CitasService.EspecialidadView;

@Controller
public class CitasPageController {
    private final CitasService service;

    public CitasPageController(CitasService service) {
        this.service = service;
    }

    @GetMapping("/reservar")
    @PreAuthorize("hasRole('PACIENTE')")
    public String reservar(
            @RequestParam(name = "id_especialidad", required = false) Integer especialidadId,
            Model model) {
        List<EspecialidadView> especialidades = service.especialidades();
        Integer seleccionada = especialidadId;
        if (seleccionada == null && !especialidades.isEmpty()) {
            seleccionada = especialidades.getFirst().id();
        }
        model.addAttribute("especialidades", especialidades);
        model.addAttribute("idEspecialidad", seleccionada);
        model.addAttribute("horarios", service.horariosDisponibles(seleccionada));
        return "paciente/reservar";
    }

    @PostMapping("/reservar")
    @PreAuthorize("hasRole('PACIENTE')")
    public String confirmarReserva(
            @AuthenticationPrincipal UsuarioUserDetails usuario,
            @RequestParam Integer id_disponibilidad,
            @RequestParam(required = false) String motivo,
            HttpServletRequest request) {
        service.reservar(
                usuario.id(), id_disponibilidad, motivo, request.getRemoteAddr());
        return "redirect:/mis-citas";
    }

    @GetMapping("/mis-citas")
    @PreAuthorize("hasRole('PACIENTE')")
    public String misCitas(
            @AuthenticationPrincipal UsuarioUserDetails usuario,
            Model model) {
        model.addAttribute("citas", service.citasPaciente(usuario.id()));
        return "paciente/citas";
    }

    @PostMapping("/cancelar-cita/{id}")
    @PreAuthorize("hasRole('PACIENTE')")
    public String cancelar(
            @AuthenticationPrincipal UsuarioUserDetails usuario,
            @PathVariable Integer id,
            HttpServletRequest request) {
        service.cancelar(usuario.id(), id, request.getRemoteAddr());
        return "redirect:/mis-citas";
    }

    @GetMapping("/doctor/citas")
    @PreAuthorize("hasRole('MEDICO')")
    public String citasMedico(
            @AuthenticationPrincipal UsuarioUserDetails usuario,
            Model model) {
        model.addAttribute("citas", service.citasMedico(usuario.id()));
        return "doctor/citas";
    }

    @GetMapping("/doctor/agenda")
    @PreAuthorize("hasRole('MEDICO')")
    public String agenda(
            @AuthenticationPrincipal UsuarioUserDetails usuario,
            Model model) {
        model.addAttribute("citas", service.agendaMedico(usuario.id()));
        return "doctor/agenda";
    }

    @GetMapping("/doctor/horarios")
    @PreAuthorize("hasRole('MEDICO')")
    public String horarios(
            @AuthenticationPrincipal UsuarioUserDetails usuario,
            Model model) {
        model.addAttribute("horarios", service.horariosMedico(usuario.id()));
        return "doctor/horarios";
    }

    @GetMapping("/doctor/atender/{id}")
    @PreAuthorize("hasRole('MEDICO')")
    public String atender(
            @AuthenticationPrincipal UsuarioUserDetails usuario,
            @PathVariable Integer id,
            Model model) {
        model.addAttribute("cita", service.citaParaAtender(usuario.id(), id));
        return "doctor/atender_cita";
    }

    @PostMapping("/doctor/guardar_atencion")
    @PreAuthorize("hasRole('MEDICO')")
    public String guardarAtencion(
            @AuthenticationPrincipal UsuarioUserDetails usuario,
            @RequestParam(name = "id_cita") Integer idCita,
            @RequestParam String diagnostico,
            @RequestParam String tratamiento,
            @RequestParam(required = false) String observaciones,
            HttpServletRequest request) {
        service.registrarAtencion(
                usuario.id(), idCita, diagnostico, tratamiento, observaciones,
                request.getRemoteAddr());
        return "redirect:/doctor/citas";
    }
}

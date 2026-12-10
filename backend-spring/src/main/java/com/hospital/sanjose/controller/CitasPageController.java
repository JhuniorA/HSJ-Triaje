package com.hospital.sanjose.controller;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
import com.hospital.sanjose.service.CitasService.CitaView;
import com.hospital.sanjose.service.CitasService.EspecialidadView;
import com.hospital.sanjose.service.CitasService.HorarioView;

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
        model.addAttribute("especialidades", especialidades.stream()
                .map(item -> new Object[] {item.id(), item.nombre()}).toList());
        model.addAttribute("id_especialidad", seleccionada);
        List<HorarioView> horarios = service.horariosDisponibles(seleccionada);
        model.addAttribute("disponibilidades", horarios.stream()
                .map(item -> new Object[] {
                        item.id(), item.estado(), item.fecha(),
                        item.horaInicio() + "–" + item.horaFin(), item.medico()
                }).toList());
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
        List<CitaView> citas = service.citasPaciente(usuario.id());
        Map<String, Long> conteos = new HashMap<>();
        for (CitaView cita : citas) {
            conteos.merge(cita.estado(), 1L, Long::sum);
        }
        model.addAttribute("citas", citasPacienteRows(citas));
        model.addAttribute("pendientes", conteos.getOrDefault("PENDIENTE", 0L));
        model.addAttribute("confirmadas", conteos.getOrDefault("CONFIRMADA", 0L));
        model.addAttribute("atendidas", conteos.getOrDefault("ATENDIDA", 0L));
        model.addAttribute("canceladas", conteos.getOrDefault("CANCELADA", 0L));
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
        model.addAttribute("citas", citasMedicoRows(service.citasMedico(usuario.id())));
        return "doctor/citas";
    }

    @GetMapping("/doctor/agenda")
    @PreAuthorize("hasRole('MEDICO')")
    public String agenda(
            @AuthenticationPrincipal UsuarioUserDetails usuario,
            Model model) {
        model.addAttribute("citas", citasMedicoRows(service.agendaMedico(usuario.id())));
        return "doctor/agenda";
    }

    @GetMapping("/doctor/horarios")
    @PreAuthorize("hasRole('MEDICO')")
    public String horarios(
            @AuthenticationPrincipal UsuarioUserDetails usuario,
            Model model) {
        List<HorarioView> horarios = service.horariosMedico(usuario.id());
        model.addAttribute("horarios", horarios.stream()
                .map(CitasPageController::horarioRow).toList());
        model.addAttribute("disponibles", horarios.stream()
                .filter(horario -> "DISPONIBLE".equals(horario.estado()))
                .count());
        model.addAttribute("ocupados", horarios.stream()
                .filter(horario -> "OCUPADO".equals(horario.estado()))
                .count());
        return "doctor/horarios";
    }

    @GetMapping("/doctor/atender/{id}")
    @PreAuthorize("hasRole('MEDICO')")
    public String atender(
            @AuthenticationPrincipal UsuarioUserDetails usuario,
            @PathVariable Integer id,
            Model model) {
        model.addAttribute("cita", citaMedicoRow(service.citaParaAtender(usuario.id(), id)));
        return "doctor/atender_cita";
    }

    @GetMapping("/dashboard/medico")
    @PreAuthorize("hasRole('MEDICO')")
    public String dashboardMedico(
            @AuthenticationPrincipal UsuarioUserDetails usuario,
            Model model) {
        List<CitaView> citas = service.citasMedico(usuario.id());
        Map<String, Long> conteos = new HashMap<>();
        for (CitaView cita : citas) {
            conteos.merge(cita.estado(), 1L, Long::sum);
        }
        LocalDate hoy = LocalDate.now();
        List<Object[]> citasHoy = citas.stream()
                .filter(cita -> hoy.equals(cita.fecha()))
                .map(CitasPageController::citaMedicoRow)
                .toList();
        model.addAttribute("nombre", usuario.nombres() == null || usuario.nombres().isBlank()
                ? "Médico"
                : usuario.nombres());
        model.addAttribute("fecha_hoy", hoy.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
        model.addAttribute("total_citas", citas.size());
        model.addAttribute("pendientes", conteos.getOrDefault("PENDIENTE", 0L));
        model.addAttribute("atendidas", conteos.getOrDefault("ATENDIDA", 0L));
        model.addAttribute("canceladas", conteos.getOrDefault("CANCELADA", 0L));
        model.addAttribute("confirmadas", conteos.getOrDefault("CONFIRMADA", 0L));
        model.addAttribute("citas_hoy", citasHoy);
        return "doctor/dashboard";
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

    private static List<Object[]> citasPacienteRows(List<CitaView> citas) {
        return citas.stream()
                .map(cita -> new Object[] {
                        cita.id(), cita.fecha(), cita.hora(), cita.persona(),
                        cita.especialidad(), cita.estado(), cita.motivo()
                })
                .toList();
    }

    private static List<Object[]> citasMedicoRows(List<CitaView> citas) {
        return citas.stream().map(CitasPageController::citaMedicoRow).toList();
    }

    private static Object[] citaMedicoRow(CitaView cita) {
        return new Object[] {
                cita.id(), cita.fecha(), cita.hora(), cita.persona(),
                cita.dni(), cita.motivo(), cita.estado()
        };
    }

    private static Object[] horarioRow(HorarioView horario) {
        return new Object[] {
                horario.id(), horario.fecha(), horario.horaInicio(),
                horario.horaFin(), horario.estado()
        };
    }
}

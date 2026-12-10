package com.hospital.sanjose.controller;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.hospital.sanjose.dto.PerfilResponse;
import com.hospital.sanjose.dto.TriajeHistorialResponse;
import com.hospital.sanjose.security.UsuarioUserDetails;
import com.hospital.sanjose.service.CitasService.CitaView;
import com.hospital.sanjose.service.HistorialPacienteService.AtencionView;
import com.hospital.sanjose.service.CitasService;
import com.hospital.sanjose.service.HistorialPacienteService;
import com.hospital.sanjose.service.PerfilService;
import com.hospital.sanjose.service.TriajeAiService;

@Controller
public class PacientePageController {
    private final CitasService citas;
    private final HistorialPacienteService historial;
    private final TriajeAiService triajes;
    private final PerfilService perfiles;

    public PacientePageController(
            CitasService citas,
            HistorialPacienteService historial,
            TriajeAiService triajes,
            PerfilService perfiles) {
        this.citas = citas;
        this.historial = historial;
        this.triajes = triajes;
        this.perfiles = perfiles;
    }

    @GetMapping("/historial")
    @PreAuthorize("hasRole('PACIENTE')")
    public String historial(@AuthenticationPrincipal UsuarioUserDetails usuario, Model model) {
        List<CitaView> citasPaciente = citas.citasPaciente(usuario.id());
        List<AtencionView> atenciones = historial.atenciones(usuario.id());
        List<TriajeHistorialResponse> historialTriajes =
                triajes.historial(usuario.id(), 0, 50).getContent();
        model.addAttribute("citas", citasPaciente.stream()
                .map(PacientePageController::citaHistorialRow).toList());
        model.addAttribute("historial_medico", atenciones.stream()
                .map(PacientePageController::atencionRow).toList());
        model.addAttribute("triajes", historialTriajes.stream()
                .map(PacientePageController::triajeRow).toList());
        return "paciente/historial";
    }

    @GetMapping("/dashboard/paciente")
    @PreAuthorize("hasRole('PACIENTE')")
    public String dashboard(
            @AuthenticationPrincipal UsuarioUserDetails usuario,
            Model model) {
        List<CitaView> citasPaciente = citas.citasPaciente(usuario.id());
        List<AtencionView> atenciones = historial.atenciones(usuario.id());
        var historialTriajes = triajes.historial(usuario.id(), 0, 50);
        Map<String, Long> conteos = new HashMap<>();
        for (CitaView cita : citasPaciente) {
            conteos.merge(cita.estado(), 1L, Long::sum);
        }

        List<Object[]> estados = new ArrayList<>();
        for (String estado : List.of("PENDIENTE", "CONFIRMADA", "ATENDIDA", "CANCELADA")) {
            long cantidad = conteos.getOrDefault(estado, 0L);
            if (cantidad > 0) {
                estados.add(new Object[] {
                        estado,
                        cantidad,
                        Math.round(cantidad * 100.0 / citasPaciente.size())
                });
            }
        }

        LocalDate hoy = LocalDate.now();
        CitaView proximaCita = citasPaciente.stream()
                .filter(cita -> cita.fecha() != null && !cita.fecha().isBefore(hoy))
                .filter(cita -> "PENDIENTE".equals(cita.estado())
                        || "CONFIRMADA".equals(cita.estado()))
                .min((primera, segunda) -> {
                    int fechaOrden = primera.fecha().compareTo(segunda.fecha());
                    return fechaOrden != 0
                            ? fechaOrden
                            : primera.hora().compareTo(segunda.hora());
                })
                .orElse(null);
        PerfilResponse perfil = perfiles.obtener(usuario.id());

        model.addAttribute("nombre", nombreORespaldo(usuario.nombres(), "Paciente"));
        model.addAttribute("fecha_hoy", hoy.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
        model.addAttribute("proxima_cita", proximaCita == null
                ? null
                : new Object[] {proximaCita.fecha(), proximaCita.persona()});
        model.addAttribute("total_citas", citasPaciente.size());
        model.addAttribute("total_historial", atenciones.size());
        model.addAttribute("total_triajes", historialTriajes.getTotalElements());
        model.addAttribute("prioridad_actual", historialTriajes.isEmpty()
                ? "BAJA"
                : historialTriajes.getContent().getFirst().prioridad());
        model.addAttribute("estados_citas", estados);
        model.addAttribute("tipo_seguro", perfil.paciente() == null
                || perfil.paciente().tipoSeguro() == null
                ? "PARTICULAR"
                : perfil.paciente().tipoSeguro());
        return "paciente/dashboard";
    }

    @GetMapping("/chatbot")
    @PreAuthorize("hasRole('PACIENTE')")
    public String chatbot() {
        return "paciente/chatbot";
    }

    private static Object[] citaHistorialRow(CitaView cita) {
        return new Object[] {
                cita.id(), cita.fecha(), cita.hora(), cita.estado(),
                cita.motivo(), cita.persona(), cita.especialidad()
        };
    }

    private static Object[] atencionRow(AtencionView atencion) {
        return new Object[] {
                atencion.citaId(), atencion.diagnostico(), atencion.tratamiento(),
                atencion.observaciones(), null, null
        };
    }

    private static Object[] triajeRow(TriajeHistorialResponse triaje) {
        return new Object[] {
                triaje.fechaInteraccion(), triaje.id(), triaje.sintomasClave(),
                triaje.prioridad(), triaje.derivacion()
        };
    }

    private static String nombreORespaldo(String nombre, String respaldo) {
        return nombre == null || nombre.isBlank() ? respaldo : nombre;
    }
}

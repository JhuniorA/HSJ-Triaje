package com.hospital.sanjose.controller;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.hospital.sanjose.model.EstadoUsuario;
import com.hospital.sanjose.model.TipoUsuario;
import com.hospital.sanjose.security.UsuarioUserDetails;
import com.hospital.sanjose.service.AdminService;
import com.hospital.sanjose.service.AdminService.Reporte;

@Controller
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {
    private final AdminService service;

    public AdminController(AdminService service) {
        this.service = service;
    }

    @GetMapping("/dashboard/admin")
    public String dashboard() { return "redirect:/admin/reportes"; }

    @GetMapping("/admin/usuarios")
    public String usuarios(Model model) {
        model.addAttribute("usuarios", service.usuarios());
        return "admin/usuarios";
    }

    @GetMapping("/admin/usuarios/nuevo")
    public String nuevoUsuario(Model model) {
        model.addAttribute("modo", "nuevo");
        return "admin/usuario-form";
    }

    @GetMapping("/admin/usuarios/editar/{id}")
    public String editarUsuario(@PathVariable Integer id, Model model) {
        model.addAttribute("usuario", service.usuario(id));
        model.addAttribute("modo", "editar");
        return "admin/usuario-form";
    }

    @PostMapping("/admin/usuarios/guardar")
    public String guardarUsuario(
            @RequestParam String nombres, @RequestParam String apellidos,
            @RequestParam String correo, @RequestParam String clave,
            @RequestParam(required = false) String telefono, @RequestParam String tipo_usuario,
            @AuthenticationPrincipal UsuarioUserDetails actor, HttpServletRequest request,
            RedirectAttributes flash) {
        try {
            service.crearUsuario(nombres, apellidos, correo, clave, telefono, tipo_usuario,
                    actor.id(), request.getRemoteAddr());
            flash.addFlashAttribute("success", "Usuario creado correctamente.");
            return "redirect:/admin/usuarios";
        } catch (IllegalArgumentException ex) { return error(flash, "/admin/usuarios/nuevo", ex); }
    }

    @PostMapping("/admin/usuarios/actualizar/{id}")
    public String actualizarUsuario(
            @PathVariable Integer id, @RequestParam String nombres, @RequestParam String apellidos,
            @RequestParam String correo, @RequestParam(required = false) String clave,
            @RequestParam(required = false) String telefono, @RequestParam String tipo_usuario,
            @RequestParam String estado, @AuthenticationPrincipal UsuarioUserDetails actor,
            HttpServletRequest request, RedirectAttributes flash) {
        try {
            service.actualizarUsuario(id, nombres, apellidos, correo, clave, telefono,
                    tipo_usuario, estado, actor.id(), request.getRemoteAddr());
            flash.addFlashAttribute("success", "Usuario actualizado correctamente.");
            return "redirect:/admin/usuarios";
        } catch (IllegalArgumentException ex) {
            return error(flash, "/admin/usuarios/editar/" + id, ex);
        }
    }

    @PostMapping("/admin/usuarios/eliminar/{id}")
    public String eliminarUsuario(
            @PathVariable Integer id, @AuthenticationPrincipal UsuarioUserDetails actor,
            HttpServletRequest request, RedirectAttributes flash) {
        try {
            service.eliminarUsuario(id, actor.id(), request.getRemoteAddr());
            flash.addFlashAttribute("success", "Usuario eliminado correctamente.");
        } catch (IllegalArgumentException ex) { addError(flash, ex); }
        return "redirect:/admin/usuarios";
    }

    @GetMapping("/admin/medicos")
    public String medicos(Model model) {
        model.addAttribute("medicos", service.medicos());
        return "admin/medicos";
    }

    @GetMapping("/admin/medicos/nuevo")
    public String nuevoMedico(Model model) {
        cargarOpcionesMedico(model);
        model.addAttribute("modo", "nuevo");
        return "admin/medico-form";
    }

    @GetMapping("/admin/medicos/editar/{id}")
    public String editarMedico(@PathVariable Integer id, Model model) {
        model.addAttribute("medico", service.medico(id));
        cargarOpcionesMedico(model);
        model.addAttribute("modo", "editar");
        return "admin/medico-form";
    }

    @PostMapping("/admin/medicos/guardar")
    public String guardarMedico(
            @RequestParam Integer id_usuario, @RequestParam Integer id_especialidad,
            @RequestParam(required = false) Integer id_consultorio,
            @RequestParam(required = false) String cmp, RedirectAttributes flash) {
        try {
            service.crearMedico(id_usuario, id_especialidad, id_consultorio, cmp);
            flash.addFlashAttribute("success", "Médico registrado correctamente.");
            return "redirect:/admin/medicos";
        } catch (IllegalArgumentException ex) { return error(flash, "/admin/medicos/nuevo", ex); }
    }

    @PostMapping("/admin/medicos/actualizar/{id}")
    public String actualizarMedico(
            @PathVariable Integer id, @RequestParam Integer id_usuario,
            @RequestParam Integer id_especialidad,
            @RequestParam(required = false) Integer id_consultorio,
            @RequestParam(required = false) String cmp, RedirectAttributes flash) {
        try {
            service.actualizarMedico(id, id_usuario, id_especialidad, id_consultorio, cmp);
            flash.addFlashAttribute("success", "Médico actualizado correctamente.");
            return "redirect:/admin/medicos";
        } catch (IllegalArgumentException ex) {
            return error(flash, "/admin/medicos/editar/" + id, ex);
        }
    }

    @PostMapping("/admin/medicos/eliminar/{id}")
    public String eliminarMedico(@PathVariable Integer id, RedirectAttributes flash) {
        try {
            service.eliminarMedico(id);
            flash.addFlashAttribute("success", "Médico eliminado correctamente.");
        } catch (IllegalArgumentException ex) { addError(flash, ex); }
        return "redirect:/admin/medicos";
    }

    @GetMapping("/admin/especialidades")
    public String especialidades(Model model) {
        model.addAttribute("especialidades", service.especialidades());
        return "admin/especialidades";
    }

    @GetMapping("/admin/especialidades/nueva")
    public String nuevaEspecialidad(Model model) {
        model.addAttribute("modo", "nuevo");
        return "admin/especialidad-form";
    }

    @GetMapping("/admin/especialidades/editar/{id}")
    public String editarEspecialidad(@PathVariable Integer id, Model model) {
        model.addAttribute("especialidad", service.especialidad(id));
        model.addAttribute("modo", "editar");
        return "admin/especialidad-form";
    }

    @PostMapping("/admin/especialidades/guardar")
    public String guardarEspecialidad(
            @RequestParam String nombre, @RequestParam(required = false) String descripcion,
            @RequestParam java.math.BigDecimal precio_base, RedirectAttributes flash) {
        try {
            service.crearEspecialidad(nombre, descripcion, precio_base);
            flash.addFlashAttribute("success", "Especialidad registrada correctamente.");
            return "redirect:/admin/especialidades";
        } catch (IllegalArgumentException ex) { return error(flash, "/admin/especialidades/nueva", ex); }
    }

    @PostMapping("/admin/especialidades/actualizar")
    public String actualizarEspecialidad(
            @RequestParam Integer id_especialidad, @RequestParam String nombre,
            @RequestParam(required = false) String descripcion,
            @RequestParam java.math.BigDecimal precio_base, RedirectAttributes flash) {
        try {
            service.actualizarEspecialidad(id_especialidad, nombre, descripcion, precio_base);
            flash.addFlashAttribute("success", "Especialidad actualizada correctamente.");
            return "redirect:/admin/especialidades";
        } catch (IllegalArgumentException ex) {
            return error(flash, "/admin/especialidades/editar/" + id_especialidad, ex);
        }
    }

    @PostMapping("/admin/especialidades/eliminar/{id}")
    public String eliminarEspecialidad(@PathVariable Integer id, RedirectAttributes flash) {
        try {
            service.eliminarEspecialidad(id);
            flash.addFlashAttribute("success", "Especialidad eliminada correctamente.");
        } catch (IllegalArgumentException ex) { addError(flash, ex); }
        return "redirect:/admin/especialidades";
    }

    @GetMapping("/admin/consultorios")
    public String consultorios(Model model) {
        model.addAttribute("consultorios", service.consultorios());
        return "admin/consultorios";
    }

    @GetMapping("/admin/consultorios/nuevo")
    public String nuevoConsultorio(Model model) {
        model.addAttribute("modo", "nuevo");
        return "admin/consultorio-form";
    }

    @GetMapping("/admin/consultorios/editar/{id}")
    public String editarConsultorio(@PathVariable Integer id, Model model) {
        model.addAttribute("consultorio", service.consultorio(id));
        model.addAttribute("modo", "editar");
        return "admin/consultorio-form";
    }

    @PostMapping("/admin/consultorios/guardar")
    public String guardarConsultorio(
            @RequestParam String nombre, @RequestParam(required = false) String ubicacion,
            @RequestParam Integer capacidad, @RequestParam String estado,
            RedirectAttributes flash) {
        try {
            service.crearConsultorio(nombre, ubicacion, capacidad, estado);
            flash.addFlashAttribute("success", "Consultorio registrado correctamente.");
            return "redirect:/admin/consultorios";
        } catch (IllegalArgumentException ex) { return error(flash, "/admin/consultorios/nuevo", ex); }
    }

    @PostMapping("/admin/consultorios/actualizar")
    public String actualizarConsultorio(
            @RequestParam Integer id_consultorio, @RequestParam String nombre,
            @RequestParam(required = false) String ubicacion, @RequestParam Integer capacidad,
            @RequestParam String estado, RedirectAttributes flash) {
        try {
            service.actualizarConsultorio(id_consultorio, nombre, ubicacion, capacidad, estado);
            flash.addFlashAttribute("success", "Consultorio actualizado correctamente.");
            return "redirect:/admin/consultorios";
        } catch (IllegalArgumentException ex) {
            return error(flash, "/admin/consultorios/editar/" + id_consultorio, ex);
        }
    }

    @PostMapping("/admin/consultorios/eliminar/{id}")
    public String eliminarConsultorio(@PathVariable Integer id, RedirectAttributes flash) {
        try {
            service.eliminarConsultorio(id);
            flash.addFlashAttribute("success", "Consultorio eliminado correctamente.");
        } catch (IllegalArgumentException ex) { addError(flash, ex); }
        return "redirect:/admin/consultorios";
    }

    @GetMapping("/admin/disponibilidad")
    public String disponibilidad(Model model) {
        model.addAttribute("disponibilidad", service.disponibilidades());
        return "admin/disponibilidad";
    }

    @GetMapping("/admin/disponibilidad/nueva")
    public String nuevaDisponibilidad(Model model) {
        cargarMedicos(model);
        model.addAttribute("modo", "nuevo");
        return "admin/disponibilidad-form";
    }

    @GetMapping("/admin/disponibilidad/editar/{id}")
    public String editarDisponibilidad(@PathVariable Integer id, Model model) {
        model.addAttribute("horario", service.disponibilidad(id));
        cargarMedicos(model);
        model.addAttribute("modo", "editar");
        return "admin/disponibilidad-form";
    }

    @PostMapping("/admin/disponibilidad/guardar")
    public String guardarDisponibilidad(
            @RequestParam Integer id_medico,
            @RequestParam @org.springframework.format.annotation.DateTimeFormat(
                    iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) LocalDate fecha,
            @RequestParam @org.springframework.format.annotation.DateTimeFormat(
                    iso = org.springframework.format.annotation.DateTimeFormat.ISO.TIME) LocalTime hora_inicio,
            @RequestParam @org.springframework.format.annotation.DateTimeFormat(
                    iso = org.springframework.format.annotation.DateTimeFormat.ISO.TIME) LocalTime hora_fin,
            @RequestParam String estado, RedirectAttributes flash) {
        try {
            service.crearDisponibilidad(id_medico, fecha, hora_inicio, hora_fin, estado);
            flash.addFlashAttribute("success", "Disponibilidad registrada correctamente.");
            return "redirect:/admin/disponibilidad";
        } catch (IllegalArgumentException ex) {
            return error(flash, "/admin/disponibilidad/nueva", ex);
        }
    }

    @PostMapping("/admin/disponibilidad/actualizar")
    public String actualizarDisponibilidad(
            @RequestParam Integer id_disponibilidad, @RequestParam Integer id_medico,
            @RequestParam @org.springframework.format.annotation.DateTimeFormat(
                    iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) LocalDate fecha,
            @RequestParam @org.springframework.format.annotation.DateTimeFormat(
                    iso = org.springframework.format.annotation.DateTimeFormat.ISO.TIME) LocalTime hora_inicio,
            @RequestParam @org.springframework.format.annotation.DateTimeFormat(
                    iso = org.springframework.format.annotation.DateTimeFormat.ISO.TIME) LocalTime hora_fin,
            @RequestParam String estado, RedirectAttributes flash) {
        try {
            service.actualizarDisponibilidad(
                    id_disponibilidad, id_medico, fecha, hora_inicio, hora_fin, estado);
            flash.addFlashAttribute("success", "Disponibilidad actualizada correctamente.");
            return "redirect:/admin/disponibilidad";
        } catch (IllegalArgumentException ex) {
            return error(flash, "/admin/disponibilidad/editar/" + id_disponibilidad, ex);
        }
    }

    @PostMapping("/admin/disponibilidad/eliminar/{id}")
    public String eliminarDisponibilidad(@PathVariable Integer id, RedirectAttributes flash) {
        try {
            service.eliminarDisponibilidad(id);
            flash.addFlashAttribute("success", "Disponibilidad eliminada correctamente.");
        } catch (IllegalArgumentException ex) { addError(flash, ex); }
        return "redirect:/admin/disponibilidad";
    }

    @GetMapping("/admin/citas")
    public String citas(Model model) {
        model.addAttribute("citas", service.citas());
        return "admin/citas";
    }

    @GetMapping("/admin/citas/nueva")
    public String nuevaCita(Model model) {
        cargarOpcionesCita(model);
        model.addAttribute("modo", "nuevo");
        return "admin/cita-form";
    }

    @GetMapping("/admin/citas/editar/{id}")
    public String editarCita(@PathVariable Integer id, Model model) {
        model.addAttribute("cita", service.cita(id));
        cargarOpcionesCita(model);
        model.addAttribute("modo", "editar");
        return "admin/cita-form";
    }

    @PostMapping("/admin/citas/guardar")
    public String guardarCita(
            @RequestParam Integer id_paciente, @RequestParam Integer id_medico,
            @RequestParam @org.springframework.format.annotation.DateTimeFormat(
                    iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) LocalDate fecha_cita,
            @RequestParam @org.springframework.format.annotation.DateTimeFormat(
                    iso = org.springframework.format.annotation.DateTimeFormat.ISO.TIME) LocalTime hora_cita,
            @RequestParam(required = false) String motivo, RedirectAttributes flash) {
        try {
            service.crearCita(id_paciente, id_medico, fecha_cita, hora_cita, motivo);
            flash.addFlashAttribute("success", "Cita registrada correctamente.");
            return "redirect:/admin/citas";
        } catch (IllegalArgumentException ex) { return error(flash, "/admin/citas/nueva", ex); }
    }

    @PostMapping("/admin/citas/actualizar")
    public String actualizarCita(
            @RequestParam Integer id_cita, @RequestParam Integer id_paciente,
            @RequestParam Integer id_medico,
            @RequestParam @org.springframework.format.annotation.DateTimeFormat(
                    iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) LocalDate fecha_cita,
            @RequestParam @org.springframework.format.annotation.DateTimeFormat(
                    iso = org.springframework.format.annotation.DateTimeFormat.ISO.TIME) LocalTime hora_cita,
            @RequestParam(required = false) String motivo, @RequestParam String estado,
            RedirectAttributes flash) {
        try {
            service.actualizarCita(
                    id_cita, id_paciente, id_medico, fecha_cita, hora_cita, motivo, estado);
            flash.addFlashAttribute("success", "Cita actualizada correctamente.");
            return "redirect:/admin/citas";
        } catch (IllegalArgumentException ex) {
            return error(flash, "/admin/citas/editar/" + id_cita, ex);
        }
    }

    @PostMapping("/admin/citas/eliminar/{id}")
    public String eliminarCita(@PathVariable Integer id, RedirectAttributes flash) {
        try {
            service.eliminarCita(id);
            flash.addFlashAttribute("success", "Cita eliminada correctamente.");
        } catch (IllegalArgumentException ex) { addError(flash, ex); }
        return "redirect:/admin/citas";
    }

    @GetMapping("/admin/facturas")
    public String facturas(Model model) {
        model.addAttribute("facturas", service.facturas());
        return "admin/facturas";
    }

    @PostMapping("/admin/facturas/anular/{id_factura}")
    public String anularFactura(
            @PathVariable Integer id_factura, @AuthenticationPrincipal UsuarioUserDetails actor,
            HttpServletRequest request, RedirectAttributes flash) {
        try {
            service.anularFactura(id_factura, actor.id(), request.getRemoteAddr());
            flash.addFlashAttribute("success", "Factura anulada correctamente.");
        } catch (IllegalArgumentException ex) { addError(flash, ex); }
        return "redirect:/admin/facturas";
    }

    @GetMapping("/admin/reportes")
    public String reportes(Model model) {
        model.addAttribute("reporte", service.reportes());
        return "admin/reportes";
    }

    @GetMapping("/admin/reportes/pdf")
    public ResponseEntity<byte[]> exportarPdfComoCsv() {
        return descargarCsv("reporte_hospital_csv.csv");
    }

    @GetMapping("/admin/reportes/excel")
    public ResponseEntity<byte[]> exportarExcelComoCsv() {
        return descargarCsv("reporte_hospital_csv.csv");
    }

    private ResponseEntity<byte[]> descargarCsv(String filename) {
        byte[] content = csv(service.reportes()).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(content);
    }

    private void cargarOpcionesMedico(Model model) {
        model.addAttribute("usuarios", service.usuariosMedicosDisponibles());
        model.addAttribute("especialidades", service.especialidades());
        model.addAttribute("consultorios", service.consultorios());
    }

    private void cargarMedicos(Model model) { model.addAttribute("medicos", service.medicos()); }

    private void cargarOpcionesCita(Model model) {
        model.addAttribute("pacientes", service.pacientes());
        model.addAttribute("medicos", service.medicos());
    }

    private static String error(RedirectAttributes flash, String target, IllegalArgumentException ex) {
        addError(flash, ex);
        return "redirect:" + target;
    }

    private static void addError(RedirectAttributes flash, IllegalArgumentException ex) {
        String message = ex.getMessage();
        flash.addFlashAttribute("error", message == null || message.isBlank()
                ? "No se pudo completar la operación." : message);
    }

    private static String csv(Reporte report) {
        StringBuilder out = new StringBuilder("\uFEFF");
        out.append("HOSPITAL SAN JOSÉ DE CHINCHA\r\n")
                .append("REPORTE EJECUTIVO (CSV; el diseño PDF/XLSX no se conserva)\r\n")
                .append("Generado,").append(report.fechaActualizacion()).append("\r\n\r\n")
                .append("Indicador,Valor\r\n")
                .append("Usuarios,").append(report.totalUsuarios()).append("\r\n")
                .append("Médicos,").append(report.totalMedicos()).append("\r\n")
                .append("Citas,").append(report.totalCitas()).append("\r\n")
                .append("Facturas,").append(report.totalFacturas()).append("\r\n")
                .append("Triajes IA,").append(report.totalTriajes()).append("\r\n")
                .append("Especialidad más demandada,").append(cell(report.especialidadTop())).append("\r\n")
                .append("Médico con más citas,").append(cell(report.medicoTop())).append("\r\n")
                .append("Prioridad IA predominante,").append(cell(report.prioridadTop())).append("\r\n")
                .append("Disponibilidad (%),").append(report.disponibilidad()).append("\r\n")
                .append("Casos críticos,").append(report.casosCriticos()).append("\r\n\r\n");
        appendMap(out, "Citas por especialidad", report.citasEspecialidad());
        appendMap(out, "Ingresos por especialidad", report.ingresosEspecialidad());
        appendMap(out, "Triajes por prioridad", report.triajesPrioridad());
        appendMap(out, "Médicos por especialidad", report.medicosEspecialidad());
        appendMap(out, "Disponibilidad por estado", report.disponibilidadEstados());
        appendMap(out, "Citas por médico", report.citasMedico());
        appendMap(out, "Tendencia mensual de citas", report.tendenciaCitas());
        return out.toString();
    }

    private static void appendMap(StringBuilder out, String title, Map<String, ?> values) {
        out.append(cell(title)).append("\r\nCategoría,Valor\r\n");
        values.forEach((key, value) ->
                out.append(cell(key)).append(',').append(cell(String.valueOf(value))).append("\r\n"));
        out.append("\r\n");
    }

    private static String cell(String value) {
        String safe = value == null ? "" : value;
        if (!safe.isEmpty() && "=+-@".indexOf(safe.charAt(0)) >= 0) safe = "'" + safe;
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }
}

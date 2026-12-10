package com.hospital.sanjose.controller;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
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

import com.hospital.sanjose.model.Cita;
import com.hospital.sanjose.model.Consultorio;
import com.hospital.sanjose.model.Disponibilidad;
import com.hospital.sanjose.model.Especialidad;
import com.hospital.sanjose.model.Factura;
import com.hospital.sanjose.model.Medico;
import com.hospital.sanjose.model.Paciente;
import com.hospital.sanjose.model.Usuario;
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
    public String dashboard(
            @AuthenticationPrincipal UsuarioUserDetails usuario,
            Model model) {
        Reporte reporte = service.reportes();
        LocalDate hoy = LocalDate.now();
        List<Cita> citasHoy = service.citas().stream()
                .filter(cita -> hoy.equals(cita.getFechaCita()))
                .toList();
        Map<String, Long> conteos = new LinkedHashMap<>();
        for (String estado : List.of("PENDIENTE", "CONFIRMADA", "ATENDIDA", "CANCELADA")) {
            conteos.put(estado, citasHoy.stream()
                    .filter(cita -> estado.equals(cita.getEstado()))
                    .count());
        }
        List<Factura> facturas = service.facturas();
        Map<String, Long> facturasCobertura = new LinkedHashMap<>();
        for (String cobertura : List.of("SIS", "PARTICULAR")) {
            facturasCobertura.put(cobertura, facturas.stream()
                    .filter(factura -> cobertura.equalsIgnoreCase(factura.getTipoCobertura()))
                    .count());
        }
        model.addAttribute("nombre", usuario.nombres());
        model.addAttribute("fecha_hoy", hoy.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")));
        model.addAttribute("total_usuarios", reporte.totalUsuarios());
        model.addAttribute("total_medicos", reporte.totalMedicos());
        model.addAttribute("total_citas", reporte.totalCitas());
        model.addAttribute("total_facturas", reporte.totalFacturas());
        model.addAttribute("total_triajes", reporte.totalTriajes());
        model.addAttribute("citas_hoy", citasHoy.size());
        model.addAttribute("citas_hoy_pendientes", conteos.get("PENDIENTE"));
        model.addAttribute("citas_hoy_atendidas", conteos.get("ATENDIDA"));
        model.addAttribute("total_triajes_urgentes", reporte.casosCriticos());
        model.addAttribute("estados_labels", new ArrayList<>(conteos.keySet()));
        model.addAttribute("estados_datos", new ArrayList<>(conteos.values()));
        model.addAttribute("facturas_labels", new ArrayList<>(facturasCobertura.keySet()));
        model.addAttribute("facturas_datos", new ArrayList<>(facturasCobertura.values()));
        return "admin/dashboard";
    }

    @GetMapping("/admin/usuarios")
    public String usuarios(Model model) {
        model.addAttribute("usuarios", service.usuarios().stream()
                .map(AdminController::usuarioRow).toList());
        return "admin/usuarios";
    }

    @GetMapping("/admin/usuarios/nuevo")
    public String nuevoUsuario(Model model) {
        model.addAttribute("modo", "nuevo");
        return "admin/nuevo_usuario";
    }

    @GetMapping("/admin/usuarios/editar/{id}")
    public String editarUsuario(@PathVariable Integer id, Model model) {
        model.addAttribute("usuario", usuarioRow(service.usuario(id)));
        model.addAttribute("roles", List.of("PACIENTE", "MEDICO", "ADMIN"));
        model.addAttribute("modo", "editar");
        return "admin/editar_usuario";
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

    @PostMapping("/admin/usuarios/inactivar/{id}")
    public String inactivarUsuario(
            @PathVariable Integer id, @AuthenticationPrincipal UsuarioUserDetails actor,
            HttpServletRequest request, RedirectAttributes flash) {
        try {
            service.inactivarUsuario(id, actor.id(), request.getRemoteAddr());
            flash.addFlashAttribute("success", "Usuario inactivado correctamente.");
        } catch (IllegalArgumentException ex) { addError(flash, ex); }
        return "redirect:/admin/usuarios";
    }

    @PostMapping("/admin/usuarios/activar/{id}")
    public String activarUsuario(
            @PathVariable Integer id, @AuthenticationPrincipal UsuarioUserDetails actor,
            HttpServletRequest request, RedirectAttributes flash) {
        try {
            service.activarUsuario(id, actor.id(), request.getRemoteAddr());
            flash.addFlashAttribute("success", "Usuario activado correctamente.");
        } catch (IllegalArgumentException ex) { addError(flash, ex); }
        return "redirect:/admin/usuarios";
    }

    @GetMapping("/admin/medicos")
    public String medicos(Model model) {
        model.addAttribute("medicos", service.medicos().stream()
                .map(AdminController::medicoListRow).toList());
        return "admin/medicos";
    }

    @GetMapping("/admin/medicos/nuevo")
    public String nuevoMedico(Model model) {
        cargarOpcionesMedico(model);
        model.addAttribute("modo", "nuevo");
        return "admin/nuevo_medico";
    }

    @GetMapping("/admin/medicos/editar/{id}")
    public String editarMedico(@PathVariable Integer id, Model model) {
        model.addAttribute("medico", medicoEditRow(service.medico(id)));
        cargarOpcionesMedico(model);
        model.addAttribute("modo", "editar");
        return "admin/editar_medico";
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

    @PostMapping("/admin/medicos/inactivar/{id}")
    public String inactivarMedico(@PathVariable Integer id, RedirectAttributes flash) {
        try {
            service.inactivarMedico(id);
            flash.addFlashAttribute("success", "Médico inactivado correctamente.");
        } catch (IllegalArgumentException ex) { addError(flash, ex); }
        return "redirect:/admin/medicos";
    }

    @PostMapping("/admin/medicos/activar/{id}")
    public String activarMedico(@PathVariable Integer id, RedirectAttributes flash) {
        try {
            service.activarMedico(id);
            flash.addFlashAttribute("success", "Médico activado correctamente.");
        } catch (IllegalArgumentException ex) { addError(flash, ex); }
        return "redirect:/admin/medicos";
    }

    @GetMapping("/admin/especialidades")
    public String especialidades(Model model) {
        model.addAttribute("especialidades", especialidadRows(service.especialidades()));
        return "admin/especialidades";
    }

    @GetMapping("/admin/especialidades/nueva")
    public String nuevaEspecialidad(Model model) {
        model.addAttribute("modo", "nuevo");
        return "admin/nueva_especialidad";
    }

    @GetMapping("/admin/especialidades/editar/{id}")
    public String editarEspecialidad(@PathVariable Integer id, Model model) {
        model.addAttribute("especialidad", especialidadRow(service.especialidad(id)));
        model.addAttribute("modo", "editar");
        return "admin/editar_especialidad";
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

    @PostMapping("/admin/especialidades/inactivar/{id}")
    public String inactivarEspecialidad(@PathVariable Integer id, RedirectAttributes flash) {
        try {
            service.inactivarEspecialidad(id);
            flash.addFlashAttribute("success", "Especialidad inactivada correctamente.");
        } catch (IllegalArgumentException ex) { addError(flash, ex); }
        return "redirect:/admin/especialidades";
    }

    @PostMapping("/admin/especialidades/activar/{id}")
    public String activarEspecialidad(@PathVariable Integer id, RedirectAttributes flash) {
        try {
            service.activarEspecialidad(id);
            flash.addFlashAttribute("success", "Especialidad activada correctamente.");
        } catch (IllegalArgumentException ex) { addError(flash, ex); }
        return "redirect:/admin/especialidades";
    }

    @GetMapping("/admin/consultorios")
    public String consultorios(Model model) {
        model.addAttribute("consultorios", consultorioRows(service.consultorios()));
        return "admin/consultorios";
    }

    @GetMapping("/admin/consultorios/nuevo")
    public String nuevoConsultorio(Model model) {
        model.addAttribute("modo", "nuevo");
        return "admin/nuevo_consultorio";
    }

    @GetMapping("/admin/consultorios/editar/{id}")
    public String editarConsultorio(@PathVariable Integer id, Model model) {
        model.addAttribute("consultorio", consultorioRow(service.consultorio(id)));
        model.addAttribute("modo", "editar");
        return "admin/editar_consultorio";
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

    @PostMapping("/admin/consultorios/deshabilitar/{id}")
    public String deshabilitarConsultorio(@PathVariable Integer id, RedirectAttributes flash) {
        try {
            service.deshabilitarConsultorio(id);
            flash.addFlashAttribute("success", "Consultorio deshabilitado correctamente.");
        } catch (IllegalArgumentException ex) { addError(flash, ex); }
        return "redirect:/admin/consultorios";
    }

    @PostMapping("/admin/consultorios/habilitar/{id}")
    public String habilitarConsultorio(@PathVariable Integer id, RedirectAttributes flash) {
        try {
            service.habilitarConsultorio(id);
            flash.addFlashAttribute("success", "Consultorio habilitado correctamente.");
        } catch (IllegalArgumentException ex) { addError(flash, ex); }
        return "redirect:/admin/consultorios";
    }

    @GetMapping("/admin/disponibilidad")
    public String disponibilidad(Model model) {
        model.addAttribute("disponibilidad", service.disponibilidades().stream()
                .map(AdminController::disponibilidadListRow).toList());
        return "admin/disponibilidad";
    }

    @GetMapping("/admin/disponibilidad/nueva")
    public String nuevaDisponibilidad(Model model) {
        cargarMedicos(model);
        model.addAttribute("modo", "nuevo");
        return "admin/nueva_disponibilidad";
    }

    @GetMapping("/admin/disponibilidad/editar/{id}")
    public String editarDisponibilidad(@PathVariable Integer id, Model model) {
        model.addAttribute("horario", disponibilidadEditRow(service.disponibilidad(id)));
        cargarMedicos(model);
        model.addAttribute("modo", "editar");
        return "admin/editar_disponibilidad";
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
        model.addAttribute("citas", service.citas().stream()
                .map(AdminController::citaListRow).toList());
        return "admin/citas";
    }

    @GetMapping("/admin/citas/nueva")
    public String nuevaCita(Model model) {
        cargarOpcionesCita(model);
        model.addAttribute("modo", "nuevo");
        return "admin/nueva_cita";
    }

    @GetMapping("/admin/citas/editar/{id}")
    public String editarCita(@PathVariable Integer id, Model model) {
        model.addAttribute("cita", citaEditRow(service.cita(id)));
        cargarOpcionesCita(model);
        model.addAttribute("modo", "editar");
        return "admin/editar_cita";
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
        model.addAttribute("facturas", service.facturas().stream()
                .map(AdminController::facturaRow).toList());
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
        Reporte reporte = service.reportes();
        model.addAttribute("reporte", reporte);
        model.addAttribute("fecha_actualizacion", reporte.fechaActualizacion());
        model.addAttribute("total_usuarios", reporte.totalUsuarios());
        model.addAttribute("total_medicos", reporte.totalMedicos());
        model.addAttribute("total_citas", reporte.totalCitas());
        model.addAttribute("total_facturas", reporte.totalFacturas());
        model.addAttribute("total_triajes", reporte.totalTriajes());
        model.addAttribute("casos_criticos", reporte.casosCriticos());
        model.addAttribute("especialidad_top", reporte.especialidadTop());
        model.addAttribute("medico_top", reporte.medicoTop());
        model.addAttribute("prioridad_top", reporte.prioridadTop());
        model.addAttribute("disponibilidad", reporte.disponibilidad());
        model.addAttribute("estado_disponibilidad", reporte.estadoDisponibilidad());
        model.addAttribute("kpis", List.of(
                new Object[] {"👥", "Usuarios", reporte.totalUsuarios(), "border-amber-400", "text-amber-600"},
                new Object[] {"🩺", "Médicos", reporte.totalMedicos(), "border-blue-400", "text-blue-600"},
                new Object[] {"📅", "Citas", reporte.totalCitas(), "border-green-400", "text-green-600"},
                new Object[] {"💳", "Facturas", reporte.totalFacturas(), "border-orange-400", "text-orange-600"},
                new Object[] {"🤖", "Triajes IA", reporte.totalTriajes(), "border-purple-400", "text-purple-600"}));
        model.addAttribute("citas_especialidad", reportRows(reporte.citasEspecialidad()));
        model.addAttribute("ingresos_especialidad", reportRows(reporte.ingresosEspecialidad()));
        model.addAttribute("triajes_prioridad", reportRows(reporte.triajesPrioridad()));
        model.addAttribute("pacientes_por_medico", reportRows(reporte.citasMedico()));
        model.addAttribute("labels_tendencia", new ArrayList<>(reporte.tendenciaCitas().keySet()));
        model.addAttribute("datos_tendencia", new ArrayList<>(reporte.tendenciaCitas().values()));
        model.addAttribute("labels_especialidad", new ArrayList<>(reporte.citasEspecialidad().keySet()));
        model.addAttribute("datos_especialidad", new ArrayList<>(reporte.citasEspecialidad().values()));
        model.addAttribute("labels_ingresos", new ArrayList<>(reporte.ingresosEspecialidad().keySet()));
        model.addAttribute("datos_ingresos", new ArrayList<>(reporte.ingresosEspecialidad().values()));
        model.addAttribute("labels_triajes", new ArrayList<>(reporte.triajesPrioridad().keySet()));
        model.addAttribute("datos_triajes", new ArrayList<>(reporte.triajesPrioridad().values()));
        model.addAttribute("labels_medicos", new ArrayList<>(reporte.medicosEspecialidad().keySet()));
        model.addAttribute("datos_medicos", new ArrayList<>(reporte.medicosEspecialidad().values()));
        model.addAttribute("labels_disponibilidad", new ArrayList<>(reporte.disponibilidadEstados().keySet()));
        model.addAttribute("datos_disponibilidad", new ArrayList<>(reporte.disponibilidadEstados().values()));
        model.addAttribute("labels_pacientes", new ArrayList<>(reporte.citasMedico().keySet()));
        model.addAttribute("datos_pacientes", new ArrayList<>(reporte.citasMedico().values()));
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
        model.addAttribute("usuarios", service.usuariosMedicosDisponibles().stream()
                .map(AdminController::usuarioRow).toList());
        model.addAttribute("especialidades", especialidadRows(service.especialidades()));
        model.addAttribute("consultorios", consultorioRows(service.consultorios()));
    }

    private void cargarMedicos(Model model) {
        model.addAttribute("medicos", service.medicos().stream()
                .map(AdminController::medicoOptionRow).toList());
    }

    private void cargarOpcionesCita(Model model) {
        model.addAttribute("pacientes", service.pacientes().stream()
                .map(AdminController::pacienteOptionRow).toList());
        model.addAttribute("medicos", service.medicos().stream()
                .map(AdminController::medicoOptionRow).toList());
    }

    private static Object[] usuarioRow(Usuario usuario) {
        return new Object[] {
                usuario.getId(), usuario.getNombres(), usuario.getApellidos(),
                usuario.getCorreo(), usuario.getTelefono(),
                usuario.getTipoUsuario().name(),
                usuario.getEstado() == null ? null : usuario.getEstado().name()
        };
    }

    private static Object[] medicoListRow(Medico medico) {
        return new Object[] {
                medico.getId(), medico.getUsuario().getNombres(),
                medico.getUsuario().getApellidos(), medico.getEspecialidad().getNombre(),
                medico.getConsultorio() == null ? null : medico.getConsultorio().getNombre(),
                medico.getCmp(), medico.getUsuario().getEstado() == null
                        ? "INACTIVO" : medico.getUsuario().getEstado().name()
        };
    }

    private static Object[] medicoOptionRow(Medico medico) {
        return new Object[] {
                medico.getId(),
                medico.getUsuario().getNombres() + " " + medico.getUsuario().getApellidos()
        };
    }

    private static Object[] medicoEditRow(Medico medico) {
        return new Object[] {
                medico.getId(), medico.getUsuario().getId(), medico.getEspecialidad().getId(),
                medico.getConsultorio() == null ? null : medico.getConsultorio().getId(),
                medico.getCmp()
        };
    }

    private static List<Object[]> especialidadRows(List<Especialidad> items) {
        return items.stream().map(AdminController::especialidadRow).toList();
    }

    private static Object[] especialidadRow(Especialidad especialidad) {
        return new Object[] {
                especialidad.getId(), especialidad.getNombre(),
                especialidad.getDescripcion(), especialidad.getPrecioBase(),
                especialidad.getEstado()
        };
    }

    private static List<Object[]> consultorioRows(List<Consultorio> items) {
        return items.stream().map(AdminController::consultorioRow).toList();
    }

    private static Object[] consultorioRow(Consultorio consultorio) {
        return new Object[] {
                consultorio.getId(), consultorio.getNombre(), consultorio.getUbicacion(),
                consultorio.getCapacidad(), consultorio.getEstado()
        };
    }

    private static Object[] disponibilidadListRow(Disponibilidad item) {
        Usuario usuario = item.getMedico().getUsuario();
        return new Object[] {
                item.getId(), item.getMedico().getId(), usuario.getNombres(),
                usuario.getApellidos(), item.getFecha(), item.getHoraInicio(),
                item.getHoraFin(), item.getEstado()
        };
    }

    private static Object[] disponibilidadEditRow(Disponibilidad item) {
        return new Object[] {
                item.getId(), item.getMedico().getId(), item.getFecha(),
                item.getHoraInicio(), item.getHoraFin(), item.getEstado()
        };
    }

    private static Object[] citaListRow(Cita cita) {
        return new Object[] {
                cita.getId(), nombre(cita.getPaciente().getUsuario()),
                nombre(cita.getMedico().getUsuario()), cita.getFechaCita(),
                cita.getHoraCita(), cita.getMotivo(), cita.getEstado()
        };
    }

    private static Object[] citaEditRow(Cita cita) {
        return new Object[] {
                cita.getId(), cita.getPaciente().getId(), cita.getMedico().getId(),
                cita.getFechaCita(), cita.getHoraCita(), cita.getMotivo(), cita.getEstado()
        };
    }

    private static Object[] pacienteOptionRow(Paciente paciente) {
        return new Object[] {paciente.getId(), nombre(paciente.getUsuario())};
    }

    private static Object[] facturaRow(Factura factura) {
        return new Object[] {
                factura.getId(), factura.getFechaFactura(), factura.getTipoCobertura(),
                factura.getMontoTotal(), factura.getMontoCubierto(), factura.getMontoPaciente(),
                factura.getEstado(), nombre(factura.getCita().getPaciente().getUsuario()),
                nombre(factura.getCita().getMedico().getUsuario())
        };
    }

    private static String nombre(Usuario usuario) {
        return usuario.getNombres() + " " + usuario.getApellidos();
    }

    private static List<Object[]> reportRows(Map<String, ?> values) {
        return values.entrySet().stream()
                .map(entry -> new Object[] {entry.getKey(), entry.getValue()})
                .toList();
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

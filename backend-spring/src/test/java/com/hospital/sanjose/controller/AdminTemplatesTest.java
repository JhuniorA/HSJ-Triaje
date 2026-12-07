package com.hospital.sanjose.controller;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.LocalDate;
import java.time.LocalTime;
import java.math.BigDecimal;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

import com.hospital.sanjose.model.Cita;
import com.hospital.sanjose.model.Consultorio;
import com.hospital.sanjose.model.Disponibilidad;
import com.hospital.sanjose.model.Especialidad;
import com.hospital.sanjose.model.EstadoUsuario;
import com.hospital.sanjose.model.Factura;
import com.hospital.sanjose.model.Medico;
import com.hospital.sanjose.model.Paciente;
import com.hospital.sanjose.model.TipoUsuario;
import com.hospital.sanjose.model.Usuario;
import com.hospital.sanjose.service.AdminService.Reporte;

class AdminTemplatesTest {
    @Test
    void destructiveAdminActionsRequirePostAndAdminRole() {
        assertNotNull(AdminController.class.getAnnotation(PreAuthorize.class));
        for (Method method : AdminController.class.getDeclaredMethods()) {
            if (method.getName().startsWith("eliminar") || method.getName().startsWith("anular")) {
                assertNotNull(method.getAnnotation(PostMapping.class), method.getName());
                assertNull(method.getAnnotation(GetMapping.class), method.getName());
            }
        }
    }

    @Test
    void adminTemplatesRenderForEmptyData() {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCacheable(false);
        TemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);

        MockServletContext servletContext = new MockServletContext();
        MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
        request.setRequestURI("/admin/usuarios");
        MockHttpServletResponse response = new MockHttpServletResponse();
        JakartaServletWebApplication webApplication =
                JakartaServletWebApplication.buildApplication(servletContext);
        WebContext context = new WebContext(
                webApplication.buildExchange(request, response), Locale.getDefault());
        context.setVariable("requestUri", "/admin/usuarios");
        context.setVariable("modo", "nuevo");
        context.setVariable("usuarios", List.of());
        context.setVariable("medicos", List.of());
        context.setVariable("especialidades", List.of());
        context.setVariable("consultorios", List.of());
        context.setVariable("disponibilidad", 0);
        context.setVariable("pacientes", List.of());
        context.setVariable("citas", List.of());
        context.setVariable("facturas", List.of());
        context.setVariable("reporte", new Reporte(
                0, 0, 0, 0, 0, Map.of(), Map.of(), Map.of(), Map.of(),
                Map.of(), Map.of(), Map.of(), "Sin datos", "Sin datos", "Sin datos",
                0, "Baja disponibilidad", 0, LocalDate.now()));
        context.setVariable("fecha_actualizacion", LocalDate.now());
        context.setVariable("casos_criticos", 0);
        context.setVariable("especialidad_top", "Sin datos");
        context.setVariable("medico_top", "Sin datos");
        context.setVariable("estado_disponibilidad", "Baja disponibilidad");
        context.setVariable("prioridad_top", "Sin datos");
        context.setVariable("kpis", List.of());
        context.setVariable("citas_especialidad", List.of());
        context.setVariable("ingresos_especialidad", List.of());
        context.setVariable("triajes_prioridad", List.of());
        context.setVariable("pacientes_por_medico", List.of());
        context.setVariable("labels_tendencia", List.of());
        context.setVariable("datos_tendencia", List.of());
        context.setVariable("labels_especialidad", List.of());
        context.setVariable("datos_especialidad", List.of());
        context.setVariable("labels_ingresos", List.of());
        context.setVariable("datos_ingresos", List.of());
        context.setVariable("labels_triajes", List.of());
        context.setVariable("datos_triajes", List.of());
        context.setVariable("labels_medicos", List.of());
        context.setVariable("datos_medicos", List.of());
        context.setVariable("labels_disponibilidad", List.of());
        context.setVariable("datos_disponibilidad", List.of());
        context.setVariable("labels_pacientes", List.of());
        context.setVariable("datos_pacientes", List.of());

        for (String view : List.of(
                "admin/usuarios", "admin/usuario-form", "admin/medicos",
                "admin/medico-form", "admin/especialidades", "admin/especialidad-form",
                "admin/consultorios", "admin/consultorio-form", "admin/disponibilidad",
                "admin/disponibilidad-form", "admin/citas", "admin/cita-form",
                "admin/facturas", "admin/reportes")) {
            if (view.equals("admin/disponibilidad")) {
                context.setVariable("disponibilidad", List.of());
            } else if (view.equals("admin/reportes")) {
                context.setVariable("disponibilidad", 0);
            }
            assertDoesNotThrow(() -> engine.process(view, context), view);
        }
        context.setVariable("requestUri", "/");
        assertDoesNotThrow(() -> engine.process("public/index", context), "public/index");

        Usuario usuario = new Usuario(
                "Ana", "Médica", "ana@example.test", "hash", "123", TipoUsuario.MEDICO,
                EstadoUsuario.ACTIVO);
        Especialidad especialidad = new Especialidad("Medicina general", "General", new BigDecimal("50.00"));
        Consultorio consultorio = new Consultorio("C-1", "Primer piso", 1, "ACTIVO");
        Medico medico = new Medico(usuario, especialidad, consultorio, "CMP-1");
        Paciente paciente = new Paciente(usuario);
        Cita cita = new Cita(paciente, medico, LocalDate.now(), LocalTime.NOON, "Control");
        Disponibilidad horario = new Disponibilidad(
                medico, LocalDate.now(), LocalTime.of(9, 0), LocalTime.of(10, 0), "DISPONIBLE");
        Factura factura = new Factura(
                cita, LocalDate.now(), "PARTICULAR", new BigDecimal("50.00"),
                BigDecimal.ZERO, new BigDecimal("50.00"), "PENDIENTE");
        context.setVariable("usuario", usuario);
        context.setVariable("medico", medico);
        context.setVariable("especialidad", especialidad);
        context.setVariable("consultorio", consultorio);
        context.setVariable("horario", horario);
        context.setVariable("cita", cita);
        context.setVariable("facturas", List.of(factura));
        context.setVariable("usuarios", List.of());
        context.setVariable("medicos", List.of(medico));
        context.setVariable("especialidades", List.of(especialidad));
        context.setVariable("consultorios", List.of(consultorio));
        context.setVariable("pacientes", List.of(paciente));
        context.setVariable("disponibilidad", List.of(horario));
        context.setVariable("citas", List.of(cita));
        context.setVariable("modo", "editar");
        for (String view : List.of(
                "admin/usuario-form", "admin/medico-form", "admin/especialidad-form",
                "admin/consultorio-form", "admin/disponibilidad-form", "admin/cita-form")) {
            assertDoesNotThrow(() -> engine.process(view, context), view);
        }
    }
}

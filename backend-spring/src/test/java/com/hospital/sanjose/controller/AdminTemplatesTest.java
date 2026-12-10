package com.hospital.sanjose.controller;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
            if (method.getName().startsWith("eliminar")
                    || method.getName().startsWith("inactivar")
                    || method.getName().startsWith("activar")
                    || method.getName().startsWith("deshabilitar")
                    || method.getName().startsWith("habilitar")
                    || method.getName().startsWith("anular")) {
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
                "admin/disponibilidad-form", "admin/citas", "admin/cita-form", "admin/sqlgpt",
                "admin/facturas", "admin/reportes")) {
            if (view.equals("admin/disponibilidad")) {
                context.setVariable("disponibilidad", List.of());
            } else if (view.equals("admin/reportes")) {
                context.setVariable("disponibilidad", 0);
            }
            assertDoesNotThrow(() -> engine.process(view, context), view);
        }
        String sqlGptHtml = engine.process("admin/sqlgpt", context);
        assertFalse(sqlGptHtml.contains("SQL generado por IA"));
        assertFalse(sqlGptHtml.contains("Solo se permiten consultas de lectura"));
        assertFalse(sqlGptHtml.contains("panel-sql"));
        assertTrue(sqlGptHtml.contains("Hallazgos y recomendaciones"));
        context.setVariable("usuarios", List.<Object[]>of(
                new Object[] {1, "Ana", "Paciente", "ana@example.test", "999", "PACIENTE", "ACTIVO"},
                new Object[] {2, "Luis", "Médico", "luis@example.test", null, "MEDICO", "INACTIVO"}));
        String usuariosHtml = engine.process("admin/usuarios", context);
        assertTrue(usuariosHtml.contains("bg-gray-50 opacity-70"));
        assertTrue(usuariosHtml.contains("bg-emerald-100 text-emerald-700"));
        assertTrue(usuariosHtml.contains("bg-gray-100 text-gray-600 ring-1 ring-gray-200"));
        assertTrue(usuariosHtml.contains("/admin/usuarios/inactivar/1"));
        assertTrue(usuariosHtml.contains("/admin/usuarios/activar/2"));
        assertTrue(usuariosHtml.contains("🚫 Inactivar"));
        assertTrue(usuariosHtml.contains("✅ Activar"));
        context.setVariable("medicos", List.<Object[]>of(
                new Object[] {11, "Luis", "Medico", "Cardiología", "C-1", "CMP-1", "ACTIVO"},
                new Object[] {12, "Ana", "Medica", "Pediatría", "C-2", "CMP-2", "INACTIVO"}));
        String medicosHtml = engine.process("admin/medicos", context);
        assertTrue(medicosHtml.contains("/admin/medicos/inactivar/11"));
        assertTrue(medicosHtml.contains("/admin/medicos/activar/12"));
        assertTrue(medicosHtml.contains("Inactivar"));
        assertTrue(medicosHtml.contains("Activar"));
        context.setVariable("especialidades", List.<Object[]>of(
                new Object[] {21, "Cardiología", "Atención cardiaca", new BigDecimal("50.00"), "ACTIVO"},
                new Object[] {22, "Pediatría", "Atención infantil", new BigDecimal("40.00"), "INACTIVO"}));
        String especialidadesHtml = engine.process("admin/especialidades", context);
        assertTrue(especialidadesHtml.contains("/admin/especialidades/inactivar/21"));
        assertTrue(especialidadesHtml.contains("/admin/especialidades/activar/22"));
        context.setVariable("consultorios", List.<Object[]>of(
                new Object[] {31, "C-1", "Piso 1", 1, "ACTIVO"},
                new Object[] {32, "C-2", "Piso 2", 2, "INACTIVO"},
                new Object[] {33, "C-3", "Piso 3", 1, "MANTENIMIENTO"}));
        String consultoriosHtml = engine.process("admin/consultorios", context);
        assertTrue(consultoriosHtml.contains("/admin/consultorios/deshabilitar/31"));
        assertTrue(consultoriosHtml.contains("/admin/consultorios/habilitar/32"));
        assertTrue(consultoriosHtml.contains("/admin/consultorios/habilitar/33"));
        context.setVariable("requestUri", "/");
        assertDoesNotThrow(() -> engine.process("public/index", context), "public/index");
        context.setVariable("nombre", "Ana");
        context.setVariable("fecha_hoy", LocalDate.now().toString());
        context.setVariable("proxima_cita", null);
        context.setVariable("total_citas", 0);
        context.setVariable("total_historial", 0);
        context.setVariable("total_triajes", 0);
        context.setVariable("prioridad_actual", "BAJA");
        context.setVariable("estados_citas", List.of());
        context.setVariable("tipo_seguro", "PARTICULAR");
        context.setVariable("nombreUsuario", "Ana");
        context.setVariable("rolUsuario", "PACIENTE");
        context.setVariable("rutaPanel", "/dashboard/paciente");
        context.setVariable("requestUri", "/chatbot");
        String chatbotHtml = engine.process("paciente/chatbot", context);
        assertTrue(chatbotHtml.contains("Resumen de tu orientación"));
        assertTrue(chatbotHtml.contains("Síntomas que mencionas"));
        assertTrue(chatbotHtml.contains("Especialidad recomendada"));
        assertTrue(chatbotHtml.contains("Qué puedes hacer ahora"));
        assertFalse(chatbotHtml.toLowerCase(Locale.ROOT).contains("confianza"));
        assertFalse(chatbotHtml.toLowerCase(Locale.ROOT).contains("nlp"));
        assertFalse(chatbotHtml.toLowerCase(Locale.ROOT).contains("modelo"));
        context.setVariable("requestUri", "/dashboard/paciente");
        assertDoesNotThrow(() -> engine.process("paciente/dashboard", context), "paciente/dashboard");
        context.setVariable("proxima_cita", new Object[] {LocalDate.now(), "Dr. Ana"});
        assertDoesNotThrow(
                () -> engine.process("paciente/dashboard", context),
                "paciente/dashboard with a next appointment");
        context.setVariable("proxima_cita", null);
        context.setVariable("pendientes", 0);
        context.setVariable("atendidas", 0);
        context.setVariable("canceladas", 0);
        context.setVariable("confirmadas", 0);
        context.setVariable("citas_hoy", List.of());
        assertDoesNotThrow(() -> engine.process("doctor/dashboard", context), "doctor/dashboard");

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

        context.setVariable("requestUri", "/perfil");
        context.setVariable("nombreUsuario", "Ana");
        context.setVariable("usuario", new Object[] {
                1, "Ana", "Paciente", "ana@example.test", "999000111", "PACIENTE", "ACTIVO"
        });
        context.setVariable("rolUsuario", "PACIENTE");
        context.setVariable("extra", new Object[] {
                "12345678", LocalDate.of(1990, 1, 1), "F", "Chincha", "SIS", "SIS-1"
        });
        String perfilPaciente = engine.process("perfil/perfil", context);
        assertTrue(perfilPaciente.contains("Volver a mi panel"));
        assertFalse(perfilPaciente.contains("admin-sidebar"));
        assertFalse(perfilPaciente.contains("sidebar-toggle"));
        assertFalse(perfilPaciente.contains("mobile-menu-button"));

        context.setVariable("usuario", new Object[] {
                2, "Ana", "Medica", "ana@example.test", "999000111", "MEDICO", "ACTIVO"
        });
        context.setVariable("rolUsuario", "MEDICO");
        context.setVariable("extra", new Object[] {"CMP-1", "General", "C-1"});
        String perfilMedico = engine.process("perfil/perfil", context);
        assertTrue(perfilMedico.contains("admin-sidebar"));
        assertTrue(perfilMedico.contains("sidebar-toggle"));

        context.setVariable("usuario", new Object[] {
                3, "Ana", "Admin", "ana@example.test", "999000111", "ADMIN", "ACTIVO"
        });
        context.setVariable("rolUsuario", "ADMIN");
        context.setVariable("extra", null);
        String perfilAdmin = engine.process("perfil/perfil", context);
        assertTrue(perfilAdmin.contains("admin-sidebar"));
        assertTrue(perfilAdmin.contains("sidebar-toggle"));
    }

    @Test
    void rendersLiveTemplatesWithoutRestrictedStaticTypeExpressions() {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCacheable(false);
        TemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);

        MockServletContext servletContext = new MockServletContext();
        MockHttpServletRequest request = new MockHttpServletRequest(servletContext);
        request.setRequestURI("/doctor/citas");
        MockHttpServletResponse response = new MockHttpServletResponse();
        WebContext context = new WebContext(
                JakartaServletWebApplication.buildApplication(servletContext)
                        .buildExchange(request, response),
                Locale.getDefault());
        context.setVariable("requestUri", "/doctor/citas");
        context.setVariable("nombreUsuario", "Ana");
        context.setVariable("rolUsuario", "MEDICO");

        LocalDate fecha = LocalDate.now();
        LocalTime hora = LocalTime.NOON;
        context.setVariable("citas", List.<Object[]>of(new Object[] {
                14, fecha, hora, "Ana Paciente", "12345678", "Control", "PENDIENTE"
        }));
        assertDoesNotThrow(() -> engine.process("doctor/agenda", context), "doctor/agenda");
        assertDoesNotThrow(() -> engine.process("doctor/citas", context), "doctor/citas");

        context.setVariable("citas", List.<Object[]>of(new Object[] {
                14, fecha, hora, "Dr. Ana", "General", "PENDIENTE", "Control"
        }));
        context.setVariable("requestUri", "/mis-citas");
        context.setVariable("rolUsuario", "PACIENTE");
        assertDoesNotThrow(() -> engine.process("paciente/citas", context), "paciente/citas");

        context.setVariable("requestUri", "/admin/citas/editar/14");
        context.setVariable("rolUsuario", "ADMIN");
        context.setVariable("cita", new Object[] {14, 2, 3, fecha, hora, "Control", "PENDIENTE"});
        context.setVariable("pacientes", List.<Object[]>of(new Object[] {2, "Ana Paciente"}));
        context.setVariable("medicos", List.<Object[]>of(new Object[] {3, "Dr. Ana"}));
        assertDoesNotThrow(() -> engine.process("admin/editar_cita", context), "admin/editar_cita");

        context.setVariable("consultorio", new Object[] {2, "Consultorio 2", "Piso 1", 2, "ACTIVO"});
        assertDoesNotThrow(
                () -> engine.process("admin/editar_consultorio", context),
                "admin/editar_consultorio");

        context.setVariable("horario", new Object[] {3, 3, fecha, hora, hora.plusHours(1), "DISPONIBLE"});
        assertDoesNotThrow(
                () -> engine.process("admin/editar_disponibilidad", context),
                "admin/editar_disponibilidad");
    }
}

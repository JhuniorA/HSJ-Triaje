package com.hospital.sanjose.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsPasswordService;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import com.hospital.sanjose.config.SecurityConfig;

@WebMvcTest(
        controllers = SecurityTestController.class,
        properties = "app.frontend-origin=http://localhost")
@Import(SecurityConfig.class)
class SecurityAndValidationHttpTest {
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @MockitoBean
    private UserDetailsPasswordService userDetailsPasswordService;

    @Test
    void patientCannotAccessAdminOrSqlGptRoutes() throws Exception {
        mockMvc.perform(get("/admin/sqlgpt")
                        .with(user("patient").roles("PACIENTE")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/doctor/agenda")
                        .with(user("patient").roles("PACIENTE")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/paciente/historial")
                        .with(user("patient").roles("PACIENTE")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/sqlgpt/consultar")
                        .with(user("patient").roles("PACIENTE")))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/ia/sqlgpt/consultar")
                        .with(user("patient").roles("PACIENTE"))
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").value("Acceso denegado."));

        mockMvc.perform(get("/api/ai/other")
                        .with(user("patient").roles("PACIENTE"))
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").value("Acceso denegado."));
    }

    @Test
    void apiNotFoundUsesTheApiErrorContract() throws Exception {
        mockMvc.perform(get("/api/not-found")
                        .with(user("patient").roles("PACIENTE"))
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensaje").value("No se encontró el recurso solicitado."));
    }

    @Test
    void apiStatusErrorsKeepTheCuratedMessageWithoutExposingDetails() throws Exception {
        mockMvc.perform(get("/api/controlled-error")
                        .with(user("admin").roles("ADMIN"))
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.mensaje").value(
                        "El análisis no está disponible temporalmente. Inténtalo más tarde."));
    }

    @Test
    void invalidTriageDtoReturnsCleanBadRequest() throws Exception {
        mockMvc.perform(post("/api/ia/triaje")
                        .with(user("patient").roles("PACIENTE"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("Los datos enviados no son válidos."));
    }

    @Test
    void csrfProtectionRejectsMutatingApiRequestsWithoutAToken() throws Exception {
        mockMvc.perform(post("/api/ia/triaje")
                        .with(user("patient").roles("PACIENTE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mensaje\":\"Tengo fiebre\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").value("Acceso denegado."));
    }

}

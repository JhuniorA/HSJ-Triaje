package com.hospital.sanjose.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsPasswordService;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.hospital.sanjose.config.SecurityConfig;
import com.hospital.sanjose.repository.EspecialidadRepository;

@WebMvcTest(
        controllers = PublicPageController.class,
        properties = "app.frontend-origin=http://localhost")
@Import(SecurityConfig.class)
class RecoveryPageHttpTest {
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @MockitoBean
    private UserDetailsPasswordService userDetailsPasswordService;

    @MockitoBean
    private EspecialidadRepository especialidades;

    @Test
    void rendersRecoveryFormWithoutCreatingASessionForCsrf() throws Exception {
        mockMvc.perform(get("/recuperar"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Recuperar contraseña")))
                .andExpect(content().string(containsString("Tu correo electrónico")))
                .andExpect(content().string(containsString("action=\"/recuperar\"")))
                .andExpect(content().string(not(containsString("name=\"_csrf\""))))
                .andExpect(result -> assertNull(result.getRequest().getSession(false)));
    }
}

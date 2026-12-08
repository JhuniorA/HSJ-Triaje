package com.hospital.sanjose.controller;

import static org.hamcrest.Matchers.containsString;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.hospital.sanjose.config.SecurityConfig;

@WebMvcTest(
        controllers = PageController.class,
        properties = "app.frontend-origin=http://localhost")
@Import(SecurityConfig.class)
class LoginPageHttpTest {
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @MockitoBean
    private UserDetailsPasswordService userDetailsPasswordService;

    @Test
    void rendersCompleteLoginFormWithoutCreatingASessionDuringViewRendering() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Iniciar Sesión")))
                .andExpect(content().string(containsString("Correo electrónico")))
                .andExpect(content().string(containsString("Contraseña")))
                .andExpect(result -> assertNull(result.getRequest().getSession(false)));
    }
}

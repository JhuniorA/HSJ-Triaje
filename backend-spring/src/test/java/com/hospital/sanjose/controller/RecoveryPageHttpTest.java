package com.hospital.sanjose.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsPasswordService;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.core.Ordered;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

import com.hospital.sanjose.config.SecurityConfig;
import com.hospital.sanjose.repository.EspecialidadRepository;

@WebMvcTest(
        controllers = PublicPageController.class,
        properties = "app.frontend-origin=http://localhost")
@Import({SecurityConfig.class, RecoveryPageHttpTest.TinyBufferConfiguration.class})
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

    @Test
    void createsDeferredCsrfSessionBeforeAFormCanCommitTheResponse() throws Exception {
        mockMvc.perform(get("/verificar_codigo"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"_csrf\"")))
                .andExpect(result -> assertNotNull(result.getRequest().getSession(false)));
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class TinyBufferConfiguration {
        @Bean
        FilterRegistrationBean<OncePerRequestFilter> tinyResponseBuffer() {
            OncePerRequestFilter filter = new OncePerRequestFilter() {
                @Override
                protected void doFilterInternal(
                        HttpServletRequest request,
                        HttpServletResponse response,
                        FilterChain filterChain) throws ServletException, IOException {
                    if ("/verificar_codigo".equals(request.getRequestURI())) {
                        response.setBufferSize(1);
                    }
                    filterChain.doFilter(request, response);
                }
            };
            FilterRegistrationBean<OncePerRequestFilter> registration =
                    new FilterRegistrationBean<>(filter);
            registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
            return registration;
        }
    }
}

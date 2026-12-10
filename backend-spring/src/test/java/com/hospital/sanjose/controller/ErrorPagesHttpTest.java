package com.hospital.sanjose.controller;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.RequestDispatcher;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.core.userdetails.UserDetailsPasswordService;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.ModelAndView;

import com.hospital.sanjose.config.SecurityConfig;
import com.hospital.sanjose.exception.GlobalExceptionHandler;

@WebMvcTest(
        controllers = {AppErrorController.class, ErrorPageController.class},
        properties = "app.frontend-origin=http://localhost")
@Import(SecurityConfig.class)
class ErrorPagesHttpTest {
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @MockitoBean
    private UserDetailsPasswordService userDetailsPasswordService;

    @Autowired
    private AppErrorController appErrorController;

    @Autowired
    private GlobalExceptionHandler globalExceptionHandler;

    @Test
    void rendersTheNotFoundViewWithTheHomeLink() throws Exception {
        mockMvc.perform(get("/ruta-inexistente").session(patientSession()))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/error")
                        .accept(MediaType.TEXT_HTML)
                        .with(request -> {
                            request.setDispatcherType(DispatcherType.ERROR);
                            return request;
                        })
                        .requestAttr(RequestDispatcher.ERROR_STATUS_CODE, 404)
                        .requestAttr(RequestDispatcher.ERROR_REQUEST_URI, "/ruta-inexistente")
                        .session(patientSession()))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("Página no encontrada")))
                .andExpect(content().string(containsString("Volver al inicio")))
                .andExpect(content().string(containsString("href=\"/\"")));
    }

    @Test
    void forwardsForbiddenPagesToTheAccessDeniedView() throws Exception {
        mockMvc.perform(get("/admin/restringido").session(patientSession()))
                .andExpect(status().isForbidden())
                .andExpect(forwardedUrl("/error/403"));

        mockMvc.perform(get("/error/403").session(patientSession()))
                .andExpect(status().isForbidden())
                .andExpect(content().string(containsString("Acceso denegado")))
                .andExpect(content().string(containsString("Volver al inicio")))
                .andExpect(content().string(containsString("href=\"/\"")));
    }

    @Test
    void rendersTheGenericErrorViewForUnexpectedServerFailures() throws Exception {
        mockMvc.perform(get("/error")
                        .accept(MediaType.TEXT_HTML)
                        .with(request -> {
                            request.setDispatcherType(DispatcherType.ERROR);
                            return request;
                        })
                        .requestAttr(RequestDispatcher.ERROR_STATUS_CODE, 500)
                        .requestAttr(RequestDispatcher.ERROR_REQUEST_URI, "/recurso")
                        .session(patientSession()))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(containsString("Error 500")))
                .andExpect(content().string(containsString("Volver al inicio")));
    }

    @Test
    void committedResponsesAreNotRenderedAgainByErrorHandlers() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        response.flushBuffer();

        ModelAndView errorView = appErrorController.handleError(
                new MockHttpServletRequest(), response);
        ModelAndView exceptionView = (ModelAndView) globalExceptionHandler.handleNotFound(
                new MockHttpServletRequest(), response);

        assertTrue(errorView.isEmpty());
        assertTrue(exceptionView.isEmpty());
    }

    private static MockHttpSession patientSession() {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new UsernamePasswordAuthenticationToken(
                "paciente",
                "unused",
                List.of(new SimpleGrantedAuthority("ROLE_PACIENTE"))));

        MockHttpSession session = new MockHttpSession();
        session.setAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                context);
        return session;
    }
}

package com.hospital.sanjose.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsPasswordService;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import com.hospital.sanjose.config.SecurityConfig;
import com.hospital.sanjose.model.EstadoUsuario;
import com.hospital.sanjose.model.TipoUsuario;
import com.hospital.sanjose.model.Usuario;
import com.hospital.sanjose.security.UsuarioUserDetails;
import com.hospital.sanjose.service.AdminService;

@WebMvcTest(
        controllers = AdminController.class,
        properties = "app.frontend-origin=http://localhost")
@Import(SecurityConfig.class)
class AdminUserPageHttpTest {
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AdminService service;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @MockitoBean
    private UserDetailsPasswordService userDetailsPasswordService;

    @Test
    void rendersUserEditPageWithActionAndCsrfToken() throws Exception {
        Usuario usuario = new Usuario(
                "Ana", "Paciente", "ana@example.test", "hash", "999000111",
                TipoUsuario.PACIENTE, EstadoUsuario.ACTIVO);
        ReflectionTestUtils.setField(usuario, "id", 14);
        when(service.usuario(14)).thenReturn(usuario);

        mockMvc.perform(get("/admin/usuarios/editar/14")
                        .with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Editar Usuario #14")))
                .andExpect(content().string(containsString(
                        "action=\"/admin/usuarios/actualizar/14\"")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));
    }

    @Test
    void missingUserEditPageRendersNotFoundInsteadOfAnInternalError() throws Exception {
        when(service.usuario(999)).thenThrow(
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado."));

        mockMvc.perform(get("/admin/usuarios/editar/999")
                        .with(user("admin").roles("ADMIN")))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("Página no encontrada")));
    }

    @Test
    void activatesInactiveUserAndReturnsSuccessMessage() throws Exception {
        UsuarioUserDetails actor = new UsuarioUserDetails(
                7, "Admin", "admin@example.test", "hash", "ADMIN", true);

        mockMvc.perform(post("/admin/usuarios/activar/14")
                        .with(user(actor))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/usuarios"))
                .andExpect(flash().attribute("success", "Usuario activado correctamente."));

        verify(service).activarUsuario(14, 7, "127.0.0.1");
    }
}

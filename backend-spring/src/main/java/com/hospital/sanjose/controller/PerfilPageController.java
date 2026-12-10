package com.hospital.sanjose.controller;

import java.util.Locale;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.hospital.sanjose.dto.PerfilResponse;
import com.hospital.sanjose.security.UsuarioUserDetails;
import com.hospital.sanjose.service.PerfilService;

@Controller
public class PerfilPageController {
    private final PerfilService perfiles;

    public PerfilPageController(PerfilService perfiles) {
        this.perfiles = perfiles;
    }

    @GetMapping("/perfil")
    @PreAuthorize("hasAnyRole('ADMIN', 'MEDICO', 'PACIENTE')")
    public String perfil(
            @AuthenticationPrincipal UsuarioUserDetails usuario,
            Model model) {
        PerfilResponse perfil = perfiles.obtener(usuario.id());
        String nombres = perfil.nombres() == null ? "" : perfil.nombres().trim();
        model.addAttribute("usuario", new Object[] {
                perfil.id(), perfil.nombres(), perfil.apellidos(), perfil.correo(),
                perfil.telefono(), perfil.tipoUsuario(), perfil.estado()
        });
        model.addAttribute("inicialUsuario", nombres.isEmpty()
                ? "?"
                : nombres.substring(0, 1).toUpperCase(Locale.ROOT));
        Object[] extra = null;
        if (perfil.paciente() != null) {
            PerfilResponse.DatosPaciente paciente = perfil.paciente();
            extra = new Object[] {
                    paciente.dni(), paciente.fechaNacimiento(), paciente.sexo(),
                    paciente.direccion(), paciente.tipoSeguro(), paciente.numeroSeguro()
            };
        } else if (perfil.medico() != null) {
            PerfilResponse.DatosMedico medico = perfil.medico();
            extra = new Object[] {medico.cmp(), medico.especialidad(), medico.consultorio()};
        }
        model.addAttribute("extra", extra);
        model.addAttribute("rolUsuario", perfil.tipoUsuario());
        return "perfil/perfil";
    }
}

package com.hospital.sanjose.service;

import java.util.Locale;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.hospital.sanjose.dto.ActualizarPerfilRequest;
import com.hospital.sanjose.dto.CambiarContrasenaRequest;
import com.hospital.sanjose.dto.PerfilResponse;
import com.hospital.sanjose.model.TipoUsuario;
import com.hospital.sanjose.model.Usuario;
import com.hospital.sanjose.repository.PerfilRepository;
import com.hospital.sanjose.repository.UsuarioRepository;
import com.hospital.sanjose.security.UsuarioUserDetails;

@Service
public class PerfilService {
    private final UsuarioRepository usuarios;
    private final PerfilRepository perfiles;
    private final PasswordEncoder passwordEncoder;

    public PerfilService(
            UsuarioRepository usuarios,
            PerfilRepository perfiles,
            PasswordEncoder passwordEncoder) {
        this.usuarios = usuarios;
        this.perfiles = perfiles;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public PerfilResponse obtener(Integer userId) {
        Usuario usuario = buscarUsuario(userId);
        PerfilResponse.DatosPaciente paciente = null;
        PerfilResponse.DatosMedico medico = null;
        if (usuario.getTipoUsuario() == TipoUsuario.PACIENTE) {
            paciente = perfiles.buscarDatosPaciente(userId).orElse(null);
        } else if (usuario.getTipoUsuario() == TipoUsuario.MEDICO) {
            medico = perfiles.buscarDatosMedico(userId).orElse(null);
        }

        return new PerfilResponse(
                usuario.getId(),
                usuario.getNombres(),
                usuario.getApellidos(),
                usuario.getCorreo(),
                usuario.getTelefono(),
                usuario.getTipoUsuario().name(),
                usuario.getEstado() == null ? null : usuario.getEstado().name(),
                paciente,
                medico);
    }

    @Transactional
    public UsuarioUserDetails actualizar(Integer userId, ActualizarPerfilRequest request) {
        Usuario usuario = buscarUsuario(userId);
        String correo = request.correo().trim().toLowerCase(Locale.ROOT);
        if (usuarios.existsByCorreoAndIdNot(correo, userId)) {
            throw correoEnUso();
        }

        if (usuario.getTipoUsuario() == TipoUsuario.PACIENTE) {
            int updated = perfiles.actualizarDatosPaciente(
                    userId,
                    limpiar(request.direccion()),
                    limpiar(request.numeroSeguro()));
            if (updated != 1) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT, "No se encontro el registro de paciente.");
            }
        }

        usuario.actualizarPerfil(
                request.nombres().trim(),
                request.apellidos().trim(),
                correo,
                limpiar(request.telefono()));
        try {
            return UsuarioUserDetails.desde(usuarios.save(usuario));
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "El correo ya esta registrado.", exception);
        }
    }

    @Transactional
    public void cambiarContrasena(Integer userId, CambiarContrasenaRequest request) {
        if (!request.contrasenaNueva().equals(request.confirmarContrasena())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Las contrasenas nuevas no coinciden.");
        }

        Usuario usuario = buscarUsuario(userId);
        if (!passwordEncoder.matches(request.contrasenaActual(), usuario.getClave())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "La contrasena actual es incorrecta.");
        }

        usuario.actualizarClave(passwordEncoder.encode(request.contrasenaNueva()));
        usuarios.save(usuario);
    }

    private Usuario buscarUsuario(Integer userId) {
        return usuarios.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No se encontro el usuario."));
    }

    private static String limpiar(String value) {
        return value == null ? null : value.trim();
    }

    private static ResponseStatusException correoEnUso() {
        return new ResponseStatusException(
                HttpStatus.CONFLICT, "El correo ya esta registrado.");
    }
}

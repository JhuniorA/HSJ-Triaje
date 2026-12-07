package com.hospital.sanjose.service;

import java.util.Locale;
import java.util.Set;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hospital.sanjose.dto.RegistroPacienteRequest;
import com.hospital.sanjose.model.EstadoUsuario;
import com.hospital.sanjose.model.Paciente;
import com.hospital.sanjose.model.TipoUsuario;
import com.hospital.sanjose.model.Usuario;
import com.hospital.sanjose.repository.PacienteRepository;
import com.hospital.sanjose.repository.UsuarioRepository;

@Service
public class RegistroPacienteService {
    private static final Set<String> SEXOS = Set.of("MASCULINO", "FEMENINO", "OTRO");
    private static final Set<String> TIPOS_SEGURO = Set.of("SIS", "PARTICULAR");

    private final UsuarioRepository usuarios;
    private final PacienteRepository pacientes;
    private final PasswordEncoder passwordEncoder;

    public RegistroPacienteService(
            UsuarioRepository usuarios,
            PacienteRepository pacientes,
            PasswordEncoder passwordEncoder) {
        this.usuarios = usuarios;
        this.pacientes = pacientes;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public boolean registrar(RegistroPacienteRequest request) {
        String correo = request.correo().trim().toLowerCase(Locale.ROOT);
        if (usuarios.existsByCorreo(correo)) {
            return false;
        }

        String sexo = request.sexo().trim().toUpperCase(Locale.ROOT);
        String tipoSeguro = request.tipoSeguro().trim().toUpperCase(Locale.ROOT);
        if (!SEXOS.contains(sexo) || !TIPOS_SEGURO.contains(tipoSeguro)) {
            throw new IllegalArgumentException("Selecciona valores válidos para sexo y seguro.");
        }

        Usuario usuario = new Usuario(
                request.nombres().trim(),
                request.apellidos().trim(),
                correo,
                passwordEncoder.encode(request.clave()),
                normalizar(request.telefono()),
                TipoUsuario.PACIENTE,
                EstadoUsuario.ACTIVO);
        Usuario guardado = usuarios.save(usuario);
        pacientes.save(new Paciente(
                guardado,
                request.dni().trim(),
                request.fechaNacimiento(),
                sexo,
                request.direccion().trim(),
                tipoSeguro,
                normalizar(request.nroSeguro())));
        return true;
    }

    private static String normalizar(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}

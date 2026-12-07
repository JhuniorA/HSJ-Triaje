package com.hospital.sanjose.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.hospital.sanjose.dto.ActualizarPerfilRequest;
import com.hospital.sanjose.dto.CambiarContrasenaRequest;
import com.hospital.sanjose.dto.PerfilResponse.DatosPaciente;
import com.hospital.sanjose.repository.PerfilRepository;
import com.hospital.sanjose.repository.UsuarioRepository;
import com.hospital.sanjose.security.WerkzeugCompatiblePasswordEncoder;
import com.hospital.sanjose.service.PerfilService;

class PerfilServiceTest {
    private static final String LEGACY_HASH = "scrypt:32768:8:1$fixed-test-salt$"
            + "430c2761e134f8c56efea268c9e2d4d94db8bf3bd5dbba5816cf6d9f6b671f75"
            + "e8730cd5eda951e0b8e597b39447489c956c55033c001e830911b4845b4547ad";

    private UsuarioRepository usuarios;
    private PerfilRepository perfiles;
    private PerfilService service;
    private WerkzeugCompatiblePasswordEncoder passwordEncoder;
    private Usuario usuario;
    private String updatedAddress;
    private String updatedInsurance;

    @BeforeEach
    void setUp() throws Exception {
        usuario = new Usuario();
        ReflectionTestUtils.setField(usuario, "id", 7);
        ReflectionTestUtils.setField(usuario, "nombres", "Ana");
        ReflectionTestUtils.setField(usuario, "apellidos", "Lopez");
        ReflectionTestUtils.setField(usuario, "correo", "ana@example.com");
        ReflectionTestUtils.setField(usuario, "clave", LEGACY_HASH);
        ReflectionTestUtils.setField(usuario, "telefono", null);
        ReflectionTestUtils.setField(usuario, "tipoUsuario", TipoUsuario.PACIENTE);
        ReflectionTestUtils.setField(usuario, "estado", EstadoUsuario.ACTIVO);
        updatedAddress = null;
        updatedInsurance = null;
        usuarios = (UsuarioRepository) Proxy.newProxyInstance(
                UsuarioRepository.class.getClassLoader(),
                new Class<?>[] {UsuarioRepository.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "findById" -> Optional.of(usuario);
                    case "existsByCorreoAndIdNot" -> false;
                    case "save" -> args[0];
                    default -> throw new UnsupportedOperationException(method.getName());
                });
        perfiles = new PerfilRepository(null) {
            @Override
            public Optional<DatosPaciente> buscarDatosPaciente(Integer userId) {
                return Optional.of(new DatosPaciente(
                        null, null, null, updatedAddress, null, updatedInsurance));
            }

            @Override
            public int actualizarDatosPaciente(
                    Integer userId, String direccion, String numeroSeguro) {
                updatedAddress = direccion;
                updatedInsurance = numeroSeguro;
                return 1;
            }
        };
        passwordEncoder = new WerkzeugCompatiblePasswordEncoder();
        service = new PerfilService(usuarios, perfiles, passwordEncoder);
    }

    @Test
    void updatesUserAndPatientProfileWithoutReturningPasswordHash() {
        var updated = service.actualizar(7, new ActualizarPerfilRequest(
                "Ana Maria", "Lopez", "ana.nueva@example.com",
                "999111222", "Calle 1", "SIS-123"));
        var response = service.obtener(7);

        assertEquals("ana.nueva@example.com", updated.correo());
        assertEquals("Ana Maria", response.nombres());
        assertEquals("PACIENTE", response.tipoUsuario());
        assertFalse(response.toString().contains(LEGACY_HASH));
        assertEquals("Calle 1", updatedAddress);
        assertEquals("SIS-123", updatedInsurance);
    }

    @Test
    void changesLegacyPasswordToBcryptAfterVerifyingCurrentPassword() {
        service.cambiarContrasena(
                7, new CambiarContrasenaRequest("test-password", "new-password", "new-password"));

        assertTrue(usuario.getClave().startsWith("$2a$"));
        assertTrue(passwordEncoder.matches("new-password", usuario.getClave()));
        assertFalse(passwordEncoder.matches("test-password", usuario.getClave()));
    }
}

package com.hospital.sanjose.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Proxy;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import com.hospital.sanjose.client.TriajeAiClient;
import com.hospital.sanjose.dto.GuardarTriajeRequest;
import com.hospital.sanjose.model.Especialidad;
import com.hospital.sanjose.model.Paciente;
import com.hospital.sanjose.model.TipoUsuario;
import com.hospital.sanjose.model.TriajeChatbot;
import com.hospital.sanjose.model.Usuario;
import com.hospital.sanjose.repository.EspecialidadRepository;
import com.hospital.sanjose.repository.PacienteRepository;
import com.hospital.sanjose.repository.TriajeChatbotRepository;

class TriajeAiServiceTest {
    private TriajeAiClient client;
    private PacienteRepository pacientes;
    private EspecialidadRepository especialidades;
    private TriajeChatbotRepository triajes;
    private TriajeAiService service;
    private Paciente paciente;
    private Especialidad especialidad;
    private TriajeChatbot savedTriaje;
    private boolean patientExists;

    @BeforeEach
    void setUp() throws Exception {
        client = new TriajeAiClient(new RestTemplate(), "test-token");

        var usuarioConstructor = Usuario.class.getDeclaredConstructor();
        usuarioConstructor.setAccessible(true);
        Usuario usuario = usuarioConstructor.newInstance();
        ReflectionTestUtils.setField(usuario, "id", 7);
        ReflectionTestUtils.setField(usuario, "tipoUsuario", TipoUsuario.PACIENTE);
        paciente = new Paciente(usuario);
        ReflectionTestUtils.setField(paciente, "id", 12);
        especialidad = new Especialidad("Medicina General");
        ReflectionTestUtils.setField(especialidad, "id", 8);

        patientExists = true;
        savedTriaje = null;
        pacientes = proxy(PacienteRepository.class, (proxy, method, args) -> {
            if (method.getName().equals("findByUsuario_Id")) {
                return patientExists ? Optional.of(paciente) : Optional.empty();
            }
            throw new UnsupportedOperationException(method.getName());
        });
        especialidades = proxy(EspecialidadRepository.class, (proxy, method, args) -> {
            if (method.getName().equals("findByNombreIgnoreCase")) {
                return Optional.of(especialidad);
            }
            throw new UnsupportedOperationException(method.getName());
        });
        triajes = proxy(TriajeChatbotRepository.class, (proxy, method, args) -> {
            if (method.getName().equals("save")) {
                savedTriaje = (TriajeChatbot) args[0];
                ReflectionTestUtils.setField(savedTriaje, "id", 31);
                return savedTriaje;
            }
            throw new UnsupportedOperationException(method.getName());
        });
        service = new TriajeAiService(client, pacientes, especialidades, triajes);
    }

    @Test
    void storesTheTranscriptUnderTheAuthenticatedPatientsDatabaseIds() {
        var response = service.guardar(7, new GuardarTriajeRequest(
                " Conversacion completa ", " fiebre ", "ALTA", "Medicina General"));

        assertEquals(31, response.idTriaje());
        assertEquals(12, savedTriaje.getPaciente().getId());
        assertEquals(8, savedTriaje.getRecomendacionEspecialidad().getId());
        assertEquals("Conversacion completa", savedTriaje.getTranscripcion());
        assertEquals("fiebre", savedTriaje.getSintomasClave());
    }

    @Test
    void rejectsSavingWhenTheAuthenticatedUserHasNoPatientRecord() {
        patientExists = false;

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> service.guardar(7, new GuardarTriajeRequest(
                        "Conversacion", "fiebre", "ALTA", "Medicina General")));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
    }

    private static <T> T proxy(
            Class<T> type, java.lang.reflect.InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(
                type.getClassLoader(), new Class<?>[] {type}, handler));
    }
}

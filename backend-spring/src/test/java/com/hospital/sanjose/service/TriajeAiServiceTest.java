package com.hospital.sanjose.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;

import java.lang.reflect.Proxy;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.response.MockRestResponseCreators;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.DefaultUriBuilderFactory;
import org.springframework.web.server.ResponseStatusException;

import com.hospital.sanjose.client.TriajeAiClient;
import com.hospital.sanjose.dto.GuardarTriajeRequest;
import com.hospital.sanjose.dto.TriajeAiRequest;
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

    @Test
    void returnsUrgentFallbackWhenTheAiServiceIsUnavailable() {
        RestTemplate restTemplate = new RestTemplate();
        restTemplate.setUriTemplateHandler(new DefaultUriBuilderFactory("http://python.test"));
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        server.expect(requestTo("http://python.test/internal/ai/v1/triaje"))
                .andRespond(request -> {
                    throw new ResourceAccessException("Connection refused");
                });
        TriajeAiService fallbackService = new TriajeAiService(
                new TriajeAiClient(restTemplate, "test-token"), pacientes, especialidades, triajes);

        var response = fallbackService.analizar(new TriajeAiRequest(
                "Tengo dolor fuerte en el pecho y me falta el aire", ""));

        assertEquals("success", response.status());
        assertEquals("CRITICA", response.prioridad());
        assertEquals("Cardiología", response.derivacion());
        assertTrue(response.respuestaBot().contains("Gracias por compartirlo"));
        assertTrue(response.orientacion().contains("urgencia ahora"));
        assertFalse(response.respuestaBot().contains("disponible"));
        assertFalse(response.respuestaBot().contains("confianza"));
        assertEquals(1, response.banderasRojas().size());
        server.verify();
    }

    @Test
    void givesAControlledSpecialtyRecommendationWhenTheAiTokenIsMissing() {
        TriajeAiService fallbackService = new TriajeAiService(
                new TriajeAiClient(new RestTemplate(), " "),
                pacientes,
                especialidades,
                triajes);

        var response = fallbackService.analizar(new TriajeAiRequest("Tengo tos", ""));

        assertEquals("success", response.status());
        assertEquals("MEDIA", response.prioridad());
        assertEquals("Neumología", response.derivacion());
        assertTrue(response.respuestaBot().contains("Gracias por compartirlo"));
        assertTrue(response.orientacion().contains("consulta médica pronto"));
        assertFalse(response.respuestaBot().contains("confianza"));
    }

    @Test
    void returnsManualContingencyWhenPythonReturnsMalformedJson() {
        RestTemplate restTemplate = new RestTemplate();
        restTemplate.setUriTemplateHandler(new DefaultUriBuilderFactory("http://python.test"));
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        server.expect(requestTo("http://python.test/internal/ai/v1/triaje"))
                .andRespond(MockRestResponseCreators.withSuccess(
                        "{invalid-json", MediaType.APPLICATION_JSON));
        TriajeAiService fallbackService = new TriajeAiService(
                new TriajeAiClient(restTemplate, "test-token"), pacientes, especialidades, triajes);

        var response = fallbackService.analizar(new TriajeAiRequest("Tengo tos", ""));

        assertEquals("success", response.status());
        assertEquals("MEDIA", response.prioridad());
        assertTrue(response.respuestaBot().contains("Gracias por compartirlo"));
        assertFalse(response.respuestaBot().contains("motor"));
        assertFalse(response.respuestaBot().contains("valoración manual"));
        assertFalse(response.respuestaBot().contains("confianza"));
        server.verify();
    }

    @Test
    void usesLocalGuidanceWhenPythonResponseOmitsTheOrientacionField() {
        RestTemplate restTemplate = new RestTemplate();
        restTemplate.setUriTemplateHandler(new DefaultUriBuilderFactory("http://python.test"));
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        server.expect(requestTo("http://python.test/internal/ai/v1/triaje"))
                .andRespond(MockRestResponseCreators.withSuccess("""
                        {
                          "status":"success",
                          "respuesta_bot":"Gracias por compartirlo.",
                          "prioridad":"MEDIA",
                          "derivacion":"Medicina General",
                          "id_especialidad":8,
                          "sintomas_detectados":[]
                        }
                        """, MediaType.APPLICATION_JSON));
        TriajeAiService fallbackService = new TriajeAiService(
                new TriajeAiClient(restTemplate, "test-token"), pacientes, especialidades, triajes);

        var response = fallbackService.analizar(new TriajeAiRequest("me duele la cabesa", ""));

        assertTrue(response.orientacion().contains("dolor de cabeza"));
        assertTrue(response.orientacion().contains("consulta médica pronto"));
        server.verify();
    }

    @Test
    void avoidsAssigningLowUrgencyWhenThereAreNotEnoughSymptomsToAssess() {
        TriajeAiService fallbackService = new TriajeAiService(
                new TriajeAiClient(new RestTemplate(), " "),
                pacientes,
                especialidades,
                triajes);

        var response = fallbackService.analizar(new TriajeAiRequest("Hola", ""));

        assertEquals("MEDIA", response.prioridad());
        assertTrue(response.orientacion().contains("dolor de cabeza"));
        assertTrue(response.orientacion().contains("consulta médica pronto"));
    }

    private static <T> T proxy(
            Class<T> type, java.lang.reflect.InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(
                type.getClassLoader(), new Class<?>[] {type}, handler));
    }
}

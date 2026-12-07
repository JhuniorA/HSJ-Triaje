package com.hospital.sanjose.service;

import java.util.Locale;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.server.ResponseStatusException;

import jakarta.validation.Valid;

import com.hospital.sanjose.client.TriajeAiClient;
import com.hospital.sanjose.dto.GuardarTriajeRequest;
import com.hospital.sanjose.dto.TriajeAiRequest;
import com.hospital.sanjose.dto.TriajeAiResponse;
import com.hospital.sanjose.dto.TriajeGuardadoResponse;
import com.hospital.sanjose.dto.TriajeHistorialResponse;
import com.hospital.sanjose.model.Especialidad;
import com.hospital.sanjose.model.Paciente;
import com.hospital.sanjose.model.TriajeChatbot;
import com.hospital.sanjose.repository.EspecialidadRepository;
import com.hospital.sanjose.repository.PacienteRepository;
import com.hospital.sanjose.repository.TriajeChatbotRepository;

@Service
@Validated
public class TriajeAiService {
    private final TriajeAiClient client;
    private final PacienteRepository pacientes;
    private final EspecialidadRepository especialidades;
    private final TriajeChatbotRepository triajes;

    public TriajeAiService(
            TriajeAiClient client,
            PacienteRepository pacientes,
            EspecialidadRepository especialidades,
            TriajeChatbotRepository triajes) {
        this.client = client;
        this.pacientes = pacientes;
        this.especialidades = especialidades;
        this.triajes = triajes;
    }

    @PreAuthorize("hasRole('PACIENTE')")
    public TriajeAiResponse analizar(@Valid TriajeAiRequest request) {
        return client.analizar(request);
    }

    @Transactional
    @PreAuthorize("hasRole('PACIENTE')")
    public TriajeGuardadoResponse guardar(
            Integer usuarioId, @Valid GuardarTriajeRequest request) {
        Paciente paciente = pacientes.findByUsuario_Id(usuarioId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No se encontro el registro de paciente."));
        String derivacion = request.derivacion().trim();
        Especialidad especialidad = especialidades.findByNombreIgnoreCase(derivacion)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "La especialidad recomendada no existe en el catalogo."));

        TriajeChatbot triaje = new TriajeChatbot(
                paciente,
                request.transcripcion().trim(),
                limpiar(request.sintomasClave()),
                request.prioridad().trim().toUpperCase(Locale.ROOT),
                especialidad);
        TriajeChatbot guardado = triajes.save(triaje);
        return new TriajeGuardadoResponse(guardado.getId(), "Triaje guardado correctamente.");
    }

    @Transactional(readOnly = true)
    @PreAuthorize("hasRole('PACIENTE')")
    public Page<TriajeHistorialResponse> historial(
            Integer usuarioId, int page, int size) {
        if (page < 0 || size < 1 || size > 50) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "La pagina debe ser valida y el tamano maximo es 50.");
        }

        Paciente paciente = pacientes.findByUsuario_Id(usuarioId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No se encontro el registro de paciente."));
        return triajes.findByPaciente_IdOrderByFechaInteraccionDesc(
                        paciente.getId(), PageRequest.of(page, size))
                .map(TriajeAiService::toResponse);
    }

    private static TriajeHistorialResponse toResponse(TriajeChatbot triaje) {
        Especialidad especialidad = triaje.getRecomendacionEspecialidad();
        return new TriajeHistorialResponse(
                triaje.getId(),
                triaje.getTranscripcion(),
                triaje.getSintomasClave(),
                triaje.getPrioridad(),
                especialidad == null ? null : especialidad.getNombre(),
                triaje.getFechaInteraccion());
    }

    private static String limpiar(String value) {
        return value == null ? null : value.trim();
    }
}

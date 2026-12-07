package com.hospital.sanjose.service;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hospital.sanjose.model.HistorialCita;
import com.hospital.sanjose.repository.HistorialCitaRepository;
import com.hospital.sanjose.repository.PacienteRepository;

@Service
public class HistorialPacienteService {
    private final PacienteRepository pacientes;
    private final HistorialCitaRepository historiales;

    public HistorialPacienteService(
            PacienteRepository pacientes,
            HistorialCitaRepository historiales) {
        this.pacientes = pacientes;
        this.historiales = historiales;
    }

    @Transactional(readOnly = true)
    public List<AtencionView> atenciones(Integer usuarioId) {
        Integer pacienteId = pacientes.findByUsuario_Id(usuarioId)
                .orElseThrow(() -> new IllegalStateException(
                        "El usuario autenticado no tiene perfil de paciente."))
                .getId();
        return historiales.findAllByCita_Paciente_IdOrderByCita_FechaCitaDesc(pacienteId)
                .stream()
                .map(item -> new AtencionView(
                        item.getCita().getId(),
                        item.getCita().getFechaCita(),
                        item.getCita().getHoraCita(),
                        item.getDiagnostico(),
                        item.getTratamiento(),
                        item.getObservaciones()))
                .toList();
    }

    public record AtencionView(
            Integer citaId,
            LocalDate fecha,
            LocalTime hora,
            String diagnostico,
            String tratamiento,
            String observaciones) {}
}

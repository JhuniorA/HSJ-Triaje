package com.hospital.sanjose.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import com.hospital.sanjose.model.Especialidad;
import com.hospital.sanjose.model.EstadoUsuario;
import com.hospital.sanjose.model.Consultorio;
import com.hospital.sanjose.model.Medico;
import com.hospital.sanjose.model.Paciente;
import com.hospital.sanjose.model.TipoUsuario;
import com.hospital.sanjose.model.Usuario;
import com.hospital.sanjose.repository.CitaRepository;
import com.hospital.sanjose.repository.ConsultorioRepository;
import com.hospital.sanjose.repository.DisponibilidadRepository;
import com.hospital.sanjose.repository.EspecialidadRepository;
import com.hospital.sanjose.repository.FacturaRepository;
import com.hospital.sanjose.repository.HistorialCitaRepository;
import com.hospital.sanjose.repository.LogSistemaRepository;
import com.hospital.sanjose.repository.MedicoRepository;
import com.hospital.sanjose.repository.PacienteRepository;
import com.hospital.sanjose.repository.TriajeChatbotRepository;
import com.hospital.sanjose.repository.UsuarioRepository;

class AdminServiceTest {
    @Test
    void catalogStatusActionsAreReversibleAndDoNotDeleteRecords() {
        MedicoRepository medicos = mock(MedicoRepository.class);
        EspecialidadRepository especialidades = mock(EspecialidadRepository.class);
        ConsultorioRepository consultorios = mock(ConsultorioRepository.class);
        Usuario usuarioMedico = new Usuario(
                "Luis", "Médico", "luis@example.test", "hash", "999000111",
                TipoUsuario.MEDICO, EstadoUsuario.ACTIVO);
        Especialidad especialidad = new Especialidad("Cardiología");
        Consultorio consultorio = new Consultorio("C-1", "Piso 1", 1, "ACTIVO");
        Medico medico = new Medico(usuarioMedico, especialidad, consultorio, "CMP-1");
        when(medicos.findDetalleById(3)).thenReturn(Optional.of(medico));
        when(especialidades.findById(4)).thenReturn(Optional.of(especialidad));
        when(consultorios.findById(5)).thenReturn(Optional.of(consultorio));
        AdminService service = new AdminService(
                mock(UsuarioRepository.class),
                medicos,
                especialidades,
                consultorios,
                mock(DisponibilidadRepository.class),
                mock(CitaRepository.class),
                mock(PacienteRepository.class),
                mock(FacturaRepository.class),
                mock(TriajeChatbotRepository.class),
                mock(HistorialCitaRepository.class),
                mock(PasswordEncoder.class),
                mock(AuditoriaService.class));

        service.inactivarMedico(3);
        assertEquals(EstadoUsuario.INACTIVO, usuarioMedico.getEstado());
        service.activarMedico(3);
        assertEquals(EstadoUsuario.ACTIVO, usuarioMedico.getEstado());

        service.inactivarEspecialidad(4);
        assertEquals("INACTIVO", especialidad.getEstado());
        service.activarEspecialidad(4);
        assertEquals("ACTIVO", especialidad.getEstado());

        service.deshabilitarConsultorio(5);
        assertEquals("INACTIVO", consultorio.getEstado());
        service.habilitarConsultorio(5);
        assertEquals("ACTIVO", consultorio.getEstado());

        verify(medicos, never()).delete(medico);
        verify(especialidades, never()).delete(especialidad);
        verify(consultorios, never()).delete(consultorio);
    }

    @Test
    void userStatusChangesKeepClinicalProfileAndDoNotDeleteTheRecord() {
        UsuarioRepository usuarios = mock(UsuarioRepository.class);
        PacienteRepository pacientes = mock(PacienteRepository.class);
        Usuario usuario = new Usuario(
                "Ana", "Paciente", "ana@example.test", "hash", "999000111",
                TipoUsuario.PACIENTE, EstadoUsuario.ACTIVO);
        AuditoriaService auditoria = mock(AuditoriaService.class);
        when(usuarios.findById(14)).thenReturn(Optional.of(usuario));
        when(pacientes.findByUsuario_Id(14)).thenReturn(Optional.of(new Paciente(usuario)));

        AdminService service = new AdminService(
                usuarios,
                mock(MedicoRepository.class),
                mock(EspecialidadRepository.class),
                mock(ConsultorioRepository.class),
                mock(DisponibilidadRepository.class),
                mock(CitaRepository.class),
                pacientes,
                mock(FacturaRepository.class),
                mock(TriajeChatbotRepository.class),
                mock(HistorialCitaRepository.class),
                mock(PasswordEncoder.class),
                auditoria);

        service.inactivarUsuario(14, 7, "127.0.0.1");

        assertEquals(EstadoUsuario.INACTIVO, usuario.getEstado());
        verify(usuarios, never()).delete(usuario);
        verify(auditoria).registrar("INACTIVAR_USUARIO", 7, "ID usuario: 14", "127.0.0.1");

        service.activarUsuario(14, 7, "127.0.0.1");

        assertEquals(EstadoUsuario.ACTIVO, usuario.getEstado());
        verify(usuarios, never()).delete(usuario);
        verify(auditoria).registrar("ACTIVAR_USUARIO", 7, "ID usuario: 14", "127.0.0.1");
        ResponseStatusException missing = assertThrows(
                ResponseStatusException.class, () -> service.usuario(404));
        assertEquals(HttpStatus.NOT_FOUND, missing.getStatusCode());
    }

    @Test
    void reportesFormatsMonthlyKeysAndOrdersSpecialtiesByIdWithoutChangingTopDemand() {
        CitaRepository citas = mock(CitaRepository.class);
        EspecialidadRepository especialidades = mock(EspecialidadRepository.class);
        FacturaRepository facturas = mock(FacturaRepository.class);
        TriajeChatbotRepository triajes = mock(TriajeChatbotRepository.class);
        MedicoRepository medicos = mock(MedicoRepository.class);
        DisponibilidadRepository disponibilidades = mock(DisponibilidadRepository.class);
        UsuarioRepository usuarios = mock(UsuarioRepository.class);

        Especialidad pediatria = especialidad(1, "Pediatría");
        Especialidad oftalmologia = especialidad(2, "Oftalmología");
        Especialidad general = especialidad(3, "Medicina general");
        when(especialidades.findAll()).thenReturn(
                List.of(general, oftalmologia, pediatria));
        when(citas.contarPorEspecialidad()).thenReturn(List.<Object[]>of(
                new Object[] {"Oftalmología", 9L},
                new Object[] {"Medicina general", 5L},
                new Object[] {"Pediatría", 2L}));
        when(citas.tendenciaMensual()).thenReturn(List.<Object[]>of(
                new Object[] {"2026-04", 4L},
                new Object[] {"2026-11", 11L},
                new Object[] {"2026-12", 12L}));
        when(citas.contarPorMedico()).thenReturn(List.of());
        when(facturas.ingresosPorEspecialidad()).thenReturn(List.of());
        when(triajes.contarPorPrioridad()).thenReturn(List.of());
        when(triajes.countByPrioridadIgnoreCaseIn(anyList())).thenReturn(0L);
        when(medicos.contarPorEspecialidad()).thenReturn(List.of());
        when(disponibilidades.contarPorEstado()).thenReturn(List.of());

        AdminService service = new AdminService(
                usuarios,
                medicos,
                especialidades,
                mock(ConsultorioRepository.class),
                disponibilidades,
                citas,
                mock(PacienteRepository.class),
                facturas,
                triajes,
                mock(HistorialCitaRepository.class),
                mock(PasswordEncoder.class),
                new AuditoriaService(mock(LogSistemaRepository.class), usuarios));

        AdminService.Reporte reporte = service.reportes();

        assertEquals(
                List.of("Pediatría", "Oftalmología", "Medicina general"),
                new ArrayList<>(reporte.citasEspecialidad().keySet()));
        assertEquals("Oftalmología", reporte.especialidadTop());
        assertEquals(
                List.of("04/2026", "11/2026", "12/2026"),
                new ArrayList<>(reporte.tendenciaCitas().keySet()));
    }

    private static Especialidad especialidad(int id, String nombre) {
        Especialidad especialidad = new Especialidad(nombre);
        ReflectionTestUtils.setField(especialidad, "id", id);
        return especialidad;
    }
}

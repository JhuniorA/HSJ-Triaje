package com.hospital.sanjose.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.hospital.sanjose.model.Cita;
import com.hospital.sanjose.model.Disponibilidad;
import com.hospital.sanjose.model.Especialidad;
import com.hospital.sanjose.model.Factura;
import com.hospital.sanjose.model.HistorialCita;
import com.hospital.sanjose.model.Medico;
import com.hospital.sanjose.model.Paciente;
import com.hospital.sanjose.repository.CitaRepository;
import com.hospital.sanjose.repository.DisponibilidadRepository;
import com.hospital.sanjose.repository.EspecialidadRepository;
import com.hospital.sanjose.repository.FacturaRepository;
import com.hospital.sanjose.repository.HistorialCitaRepository;
import com.hospital.sanjose.repository.MedicoRepository;
import com.hospital.sanjose.repository.PacienteRepository;

@Service
public class CitasService {
    private final CitaRepository citas;
    private final PacienteRepository pacientes;
    private final MedicoRepository medicos;
    private final EspecialidadRepository especialidades;
    private final FacturaRepository facturas;
    private final DisponibilidadRepository disponibilidades;
    private final HistorialCitaRepository historiales;
    private final NotificacionService notificaciones;
    private final AuditoriaService auditoria;

    public CitasService(
            CitaRepository citas,
            PacienteRepository pacientes,
            MedicoRepository medicos,
            EspecialidadRepository especialidades,
            FacturaRepository facturas,
            DisponibilidadRepository disponibilidades,
            HistorialCitaRepository historiales,
            NotificacionService notificaciones,
            AuditoriaService auditoria) {
        this.citas = citas;
        this.pacientes = pacientes;
        this.medicos = medicos;
        this.especialidades = especialidades;
        this.facturas = facturas;
        this.disponibilidades = disponibilidades;
        this.historiales = historiales;
        this.notificaciones = notificaciones;
        this.auditoria = auditoria;
    }

    @Transactional(readOnly = true)
    public List<EspecialidadView> especialidades() {
        return especialidades.findAll().stream()
                .map(item -> new EspecialidadView(item.getId(), item.getNombre()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<HorarioView> horariosDisponibles(Integer especialidadId) {
        if (especialidadId == null) {
            return List.of();
        }
        return disponibilidades
                .findByMedico_Especialidad_IdAndEstadoAndFechaGreaterThanEqualOrderByFechaAscHoraInicioAsc(
                        especialidadId, "DISPONIBLE", LocalDate.now())
                .stream()
                .map(CitasService::aHorario)
                .toList();
    }

    @Transactional
    public void reservar(
            Integer usuarioId, Integer disponibilidadId, String motivo, String ip) {
        Paciente paciente = pacientes.findByUsuario_Id(usuarioId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No se encontró el perfil de paciente."));
        Disponibilidad horario = disponibilidades
                .buscarDisponibleParaReserva(disponibilidadId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT, "El horario ya no está disponible."));
        if (horario.getFecha().isBefore(LocalDate.now())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "No se puede reservar un horario pasado.");
        }
        Cita cita = citas.save(new Cita(
                paciente,
                horario.getMedico(),
                horario.getFecha(),
                horario.getHoraInicio(),
                limitar(motivo, 255)));
        BigDecimal montoTotal = horario.getMedico().getEspecialidad().getPrecioBase();
        if (montoTotal == null) {
            montoTotal = BigDecimal.ZERO;
        }
        boolean cubiertoPorSIS = "SIS".equals(paciente.getTipoSeguro());
        BigDecimal montoCubierto = cubiertoPorSIS ? montoTotal : BigDecimal.ZERO;
        BigDecimal montoPaciente = cubiertoPorSIS ? BigDecimal.ZERO : montoTotal;
        String tipoCobertura = cubiertoPorSIS ? "SIS" : "PARTICULAR";
        facturas.save(new Factura(
                cita,
                LocalDate.now(),
                tipoCobertura,
                montoTotal,
                montoCubierto,
                montoPaciente,
                cubiertoPorSIS ? "PENDIENTE" : "PAGADA"));
        horario.ocupar();
        auditoria.registrar("CREAR_CITA", usuarioId,
                "ID cita: " + cita.getId(), ip);
        notificaciones.crear(
                usuarioId,
                "Tu cita fue registrada. Monto a pagar: S/. "
                        + montoPaciente.setScale(2).toPlainString(),
                "cita");
    }

    @Transactional(readOnly = true)
    public List<CitaView> citasPaciente(Integer usuarioId) {
        Paciente paciente = pacientes.findByUsuario_Id(usuarioId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No se encontró el perfil de paciente."));
        return citas.findByPaciente_IdOrderByFechaCitaDesc(paciente.getId()).stream()
                .map(CitasService::citaPacienteView)
                .toList();
    }

    @Transactional
    public void cancelar(Integer usuarioId, Integer idCita, String ip) {
        Paciente paciente = pacientes.findByUsuario_Id(usuarioId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No se encontró el perfil de paciente."));
        Cita cita = citas.buscarDePaciente(idCita, paciente.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No se encontró la cita."));
        if (!List.of("PENDIENTE", "CONFIRMADA").contains(cita.getEstado())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "La cita ya no se puede cancelar.");
        }

        cita.cancelar();
        disponibilidades.findFirstByMedico_IdAndFechaAndHoraInicio(
                        cita.getMedico().getId(), cita.getFechaCita(), cita.getHoraCita())
                .filter(slot -> "OCUPADO".equals(slot.getEstado()))
                .ifPresent(Disponibilidad::liberar);

        auditoria.registrar("CANCELAR_CITA", usuarioId,
                "ID cita: " + idCita, ip);
        notificaciones.crear(
                usuarioId, "Tu cita #" + idCita + " fue cancelada.", "cancelacion");
    }

    @Transactional(readOnly = true)
    public List<CitaView> citasMedico(Integer usuarioId) {
        Medico medico = medicoDeUsuario(usuarioId);
        return citas.findByMedico_IdOrderByFechaCitaDesc(medico.getId()).stream()
                .map(CitasService::citaMedicoView)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CitaView> agendaMedico(Integer usuarioId) {
        Medico medico = medicoDeUsuario(usuarioId);
        return citas.findByMedico_IdAndFechaCitaGreaterThanEqualOrderByFechaCitaAscHoraCitaAsc(
                        medico.getId(), LocalDate.now())
                .stream()
                .map(CitasService::citaMedicoView)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<HorarioView> horariosMedico(Integer usuarioId) {
        Medico medico = medicoDeUsuario(usuarioId);
        return disponibilidades.findByMedico_IdOrderByFechaAscHoraInicioAsc(medico.getId())
                .stream()
                .map(CitasService::aHorario)
                .toList();
    }

    @Transactional(readOnly = true)
    public CitaView citaParaAtender(Integer usuarioId, Integer idCita) {
        Medico medico = medicoDeUsuario(usuarioId);
        Cita cita = citas.buscarDeMedico(idCita, medico.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No se encontró la cita asignada."));
        return citaMedicoView(cita);
    }

    @Transactional
    public void registrarAtencion(
            Integer usuarioId,
            Integer idCita,
            String diagnostico,
            String tratamiento,
            String observaciones,
            String ip) {
        Medico medico = medicoDeUsuario(usuarioId);
        Cita cita = citas.buscarDeMedico(idCita, medico.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No se encontró la cita asignada."));
        if (!List.of("PENDIENTE", "CONFIRMADA").contains(cita.getEstado())
                || historiales.existsByCita_Id(idCita)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "La atención de esta cita ya fue registrada.");
        }
        String diagnosticoValidado = validarObligatorio(diagnostico, "El diagnóstico es obligatorio.");
        String tratamientoValidado = validarObligatorio(tratamiento, "El tratamiento es obligatorio.");
        historiales.save(new HistorialCita(
                cita,
                limitar(diagnosticoValidado, 255),
                limitar(tratamientoValidado, 255),
                limitar(observaciones, 500)));
        cita.marcarAtendida();
        Integer idPacienteUsuario = cita.getPaciente().getUsuario().getId();
        auditoria.registrar("REGISTRAR_ATENCION", usuarioId,
                "ID cita: " + idCita, ip);
        notificaciones.crear(
                idPacienteUsuario,
                "La atención de tu cita #" + idCita + " fue registrada.",
                "info");
    }

    private Medico medicoDeUsuario(Integer usuarioId) {
        return medicos.findByUsuario_Id(usuarioId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No se encontró el perfil médico."));
    }

    private static CitaView citaPacienteView(Cita cita) {
        return new CitaView(
                cita.getId(),
                cita.getFechaCita(),
                cita.getHoraCita(),
                nombre(cita.getMedico().getUsuario()),
                cita.getMedico().getEspecialidad().getNombre(),
                null,
                cita.getMotivo(),
                cita.getEstado());
    }

    private static CitaView citaMedicoView(Cita cita) {
        Paciente paciente = cita.getPaciente();
        return new CitaView(
                cita.getId(),
                cita.getFechaCita(),
                cita.getHoraCita(),
                nombre(paciente.getUsuario()),
                null,
                paciente.getDni(),
                cita.getMotivo(),
                cita.getEstado());
    }

    private static HorarioView aHorario(Disponibilidad horario) {
        return new HorarioView(
                horario.getId(),
                horario.getFecha(),
                horario.getHoraInicio(),
                horario.getHoraFin(),
                nombre(horario.getMedico().getUsuario()),
                horario.getEstado());
    }

    private static String nombre(com.hospital.sanjose.model.Usuario usuario) {
        return (usuario.getNombres() + " " + usuario.getApellidos()).trim();
    }

    private static String validarObligatorio(String value, String mensaje) {
        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, mensaje);
        }
        return value.trim();
    }

    private static String limitar(String value, int length) {
        if (value == null) {
            return "";
        }
        return value.length() <= length ? value : value.substring(0, length);
    }

    public record EspecialidadView(Integer id, String nombre) {}

    public record HorarioView(
            Integer id,
            LocalDate fecha,
            LocalTime horaInicio,
            LocalTime horaFin,
            String medico,
            String estado) {}

    public record CitaView(
            Integer id,
            LocalDate fecha,
            LocalTime hora,
            String persona,
            String especialidad,
            String dni,
            String motivo,
            String estado) {}
}

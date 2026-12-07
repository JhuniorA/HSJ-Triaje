package com.hospital.sanjose.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.hospital.sanjose.model.Cita;
import com.hospital.sanjose.model.Disponibilidad;
import com.hospital.sanjose.model.Especialidad;
import com.hospital.sanjose.model.EstadoUsuario;
import com.hospital.sanjose.model.Factura;
import com.hospital.sanjose.model.LogSistema;
import com.hospital.sanjose.model.Medico;
import com.hospital.sanjose.model.Notificacion;
import com.hospital.sanjose.model.Paciente;
import com.hospital.sanjose.model.TipoUsuario;
import com.hospital.sanjose.model.Usuario;
import com.hospital.sanjose.repository.CitaRepository;
import com.hospital.sanjose.repository.DisponibilidadRepository;
import com.hospital.sanjose.repository.EspecialidadRepository;
import com.hospital.sanjose.repository.FacturaRepository;
import com.hospital.sanjose.repository.HistorialCitaRepository;
import com.hospital.sanjose.repository.LogSistemaRepository;
import com.hospital.sanjose.repository.MedicoRepository;
import com.hospital.sanjose.repository.NotificacionRepository;
import com.hospital.sanjose.repository.PacienteRepository;
import com.hospital.sanjose.repository.UsuarioRepository;

class CitasServiceTest {
    @Test
    void createsPendingSISInvoiceWithFullCoverage() {
        Fixture fixture = fixture("SIS");

        fixture.service.reservar(7, 20, "Consulta", "127.0.0.1");

        assertEquals("SIS", fixture.factura.get().getTipoCobertura());
        assertEquals(new BigDecimal("125.50"), fixture.factura.get().getMontoTotal());
        assertEquals(new BigDecimal("125.50"), fixture.factura.get().getMontoCubierto());
        assertEquals(new BigDecimal("0"), fixture.factura.get().getMontoPaciente());
        assertEquals("PENDIENTE", fixture.factura.get().getEstado());
        assertEquals(
                "Tu cita fue registrada. Monto a pagar: S/. 0.00",
                fixture.notificacion.get().getMensaje());
    }

    @Test
    void createsPaidParticularInvoiceForPatientAmount() {
        Fixture fixture = fixture("PARTICULAR");

        fixture.service.reservar(7, 20, "Consulta", "127.0.0.1");

        assertEquals("PARTICULAR", fixture.factura.get().getTipoCobertura());
        assertEquals(new BigDecimal("0"), fixture.factura.get().getMontoCubierto());
        assertEquals(new BigDecimal("125.50"), fixture.factura.get().getMontoPaciente());
        assertEquals("PAGADA", fixture.factura.get().getEstado());
        assertEquals(
                "Tu cita fue registrada. Monto a pagar: S/. 125.50",
                fixture.notificacion.get().getMensaje());
    }

    private static Fixture fixture(String tipoSeguro) {
        Usuario usuario = new Usuario(
                "Ana", "Paciente", "ana@example.com", "hash", null,
                TipoUsuario.PACIENTE, EstadoUsuario.ACTIVO);
        ReflectionTestUtils.setField(usuario, "id", 7);
        Paciente paciente = new Paciente(usuario);
        ReflectionTestUtils.setField(paciente, "tipoSeguro", tipoSeguro);

        Especialidad especialidad = new Especialidad(
                "Medicina General", "Consulta", new BigDecimal("125.50"));
        Medico medico = new Medico(usuario, especialidad, null, "CMP-1");
        Disponibilidad horario = new Disponibilidad(
                medico, LocalDate.now().plusDays(1), LocalTime.of(10, 0),
                LocalTime.of(11, 0), "DISPONIBLE");

        AtomicReference<Factura> factura = new AtomicReference<>();
        AtomicReference<Notificacion> notificacion = new AtomicReference<>();

        CitaRepository citas = proxy(CitaRepository.class, (method, args) -> {
            if (method.equals("save")) {
                Cita cita = (Cita) args[0];
                ReflectionTestUtils.setField(cita, "id", 31);
                return cita;
            }
            throw new UnsupportedOperationException(method);
        });
        PacienteRepository pacientes = proxy(PacienteRepository.class, (method, args) -> {
            if (method.equals("findByUsuario_Id")) {
                return Optional.of(paciente);
            }
            throw new UnsupportedOperationException(method);
        });
        DisponibilidadRepository disponibilidades = proxy(
                DisponibilidadRepository.class, (method, args) -> {
                    if (method.equals("buscarDisponibleParaReserva")) {
                        return Optional.of(horario);
                    }
                    throw new UnsupportedOperationException(method);
                });
        FacturaRepository facturas = proxy(FacturaRepository.class, (method, args) -> {
            if (method.equals("save")) {
                factura.set((Factura) args[0]);
                return args[0];
            }
            throw new UnsupportedOperationException(method);
        });
        NotificacionRepository notificacionRepository = proxy(
                NotificacionRepository.class, (method, args) -> {
                    if (method.equals("save")) {
                        notificacion.set((Notificacion) args[0]);
                        return args[0];
                    }
                    throw new UnsupportedOperationException(method);
                });
        UsuarioRepository usuarios = proxy(UsuarioRepository.class, (method, args) -> {
            if (method.equals("findById")) {
                return Optional.of(usuario);
            }
            throw new UnsupportedOperationException(method);
        });
        LogSistemaRepository logs = proxy(LogSistemaRepository.class, (method, args) -> {
            if (method.equals("save")) {
                return (LogSistema) args[0];
            }
            throw new UnsupportedOperationException(method);
        });

        CitasService service = new CitasService(
                citas,
                pacientes,
                proxy(MedicoRepository.class, CitasServiceTest::unsupported),
                proxy(EspecialidadRepository.class, CitasServiceTest::unsupported),
                facturas,
                disponibilidades,
                proxy(HistorialCitaRepository.class, CitasServiceTest::unsupported),
                new NotificacionService(notificacionRepository),
                new AuditoriaService(logs, usuarios));
        return new Fixture(service, factura, notificacion);
    }

    private static Object unsupported(String method, Object[] args) {
        throw new UnsupportedOperationException(method);
    }

    private static <T> T proxy(
            Class<T> type, RepositoryCall handler) {
        return type.cast(Proxy.newProxyInstance(
                type.getClassLoader(),
                new Class<?>[] {type},
                (proxy, method, args) -> handler.invoke(method.getName(), args)));
    }

    @FunctionalInterface
    private interface RepositoryCall {
        Object invoke(String method, Object[] args);
    }

    private record Fixture(
            CitasService service,
            AtomicReference<Factura> factura,
            AtomicReference<Notificacion> notificacion) {}
}

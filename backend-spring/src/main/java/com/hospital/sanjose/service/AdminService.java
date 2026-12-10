package com.hospital.sanjose.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.hospital.sanjose.model.Cita;
import com.hospital.sanjose.model.Consultorio;
import com.hospital.sanjose.model.Disponibilidad;
import com.hospital.sanjose.model.Especialidad;
import com.hospital.sanjose.model.EstadoUsuario;
import com.hospital.sanjose.model.Factura;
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
import com.hospital.sanjose.repository.MedicoRepository;
import com.hospital.sanjose.repository.PacienteRepository;
import com.hospital.sanjose.repository.TriajeChatbotRepository;
import com.hospital.sanjose.repository.UsuarioRepository;

@Service
public class AdminService {
    private static final List<String> ESTADOS_CITA =
            List.of("PENDIENTE", "CONFIRMADA", "ATENDIDA", "CANCELADA");
    private static final List<String> ESTADOS_DISPONIBILIDAD =
            List.of("DISPONIBLE", "OCUPADO", "INACTIVO");

    private final UsuarioRepository usuarios;
    private final MedicoRepository medicos;
    private final EspecialidadRepository especialidades;
    private final ConsultorioRepository consultorios;
    private final DisponibilidadRepository disponibilidades;
    private final CitaRepository citas;
    private final PacienteRepository pacientes;
    private final FacturaRepository facturas;
    private final TriajeChatbotRepository triajes;
    private final HistorialCitaRepository historiales;
    private final PasswordEncoder passwordEncoder;
    private final AuditoriaService auditoria;

    public AdminService(
            UsuarioRepository usuarios,
            MedicoRepository medicos,
            EspecialidadRepository especialidades,
            ConsultorioRepository consultorios,
            DisponibilidadRepository disponibilidades,
            CitaRepository citas,
            PacienteRepository pacientes,
            FacturaRepository facturas,
            TriajeChatbotRepository triajes,
            HistorialCitaRepository historiales,
            PasswordEncoder passwordEncoder,
            AuditoriaService auditoria) {
        this.usuarios = usuarios;
        this.medicos = medicos;
        this.especialidades = especialidades;
        this.consultorios = consultorios;
        this.disponibilidades = disponibilidades;
        this.citas = citas;
        this.pacientes = pacientes;
        this.facturas = facturas;
        this.triajes = triajes;
        this.historiales = historiales;
        this.passwordEncoder = passwordEncoder;
        this.auditoria = auditoria;
    }

    @Transactional(readOnly = true)
    public List<Usuario> usuarios() { return usuarios.findAll(); }
    @Transactional(readOnly = true)
    public Usuario usuario(Integer id) { return require(usuarios.findById(id), "Usuario no encontrado."); }
    @Transactional(readOnly = true)
    public List<Medico> medicos() { return medicos.findAllByOrderByIdAsc(); }
    @Transactional(readOnly = true)
    public Medico medico(Integer id) { return require(medicos.findDetalleById(id), "Médico no encontrado."); }
    @Transactional(readOnly = true)
    public List<Especialidad> especialidades() { return especialidades.findAll(); }
    @Transactional(readOnly = true)
    public Especialidad especialidad(Integer id) {
        return require(especialidades.findById(id), "Especialidad no encontrada.");
    }
    @Transactional(readOnly = true)
    public List<Consultorio> consultorios() { return consultorios.findAll(); }
    @Transactional(readOnly = true)
    public Consultorio consultorio(Integer id) {
        return require(consultorios.findById(id), "Consultorio no encontrado.");
    }
    @Transactional(readOnly = true)
    public List<Disponibilidad> disponibilidades() {
        return disponibilidades.findAllByOrderByFechaDesc();
    }
    @Transactional(readOnly = true)
    public Disponibilidad disponibilidad(Integer id) {
        return require(disponibilidades.findDetalleById(id), "Horario no encontrado.");
    }
    @Transactional(readOnly = true)
    public List<Cita> citas() { return citas.findAllByOrderByIdAsc(); }
    @Transactional(readOnly = true)
    public Cita cita(Integer id) { return require(citas.findDetalleById(id), "Cita no encontrada."); }
    @Transactional(readOnly = true)
    public List<Paciente> pacientes() { return pacientes.findAllByOrderByIdAsc(); }
    @Transactional(readOnly = true)
    public List<Usuario> usuariosMedicosDisponibles() {
        return usuarios.findByTipoUsuarioOrderByNombresAsc(TipoUsuario.MEDICO).stream()
                .filter(usuario -> medicos.findByUsuario_Id(usuario.getId()).isEmpty())
                .toList();
    }
    @Transactional(readOnly = true)
    public List<Factura> facturas() { return facturas.findAllByOrderByIdDesc(); }

    @Transactional
    public Usuario crearUsuario(
            String nombres, String apellidos, String correo, String clave, String telefono,
            String rol, Integer actorId, String ip) {
        String email = obligatorio(correo, "Correo");
        if (usuarios.existsByCorreo(email)) {
            throw new IllegalArgumentException("El correo ya está registrado.");
        }
        Usuario creado = usuarios.save(new Usuario(
                obligatorio(nombres, "Nombres"),
                obligatorio(apellidos, "Apellidos"),
                email,
                passwordEncoder.encode(obligatorio(clave, "Contraseña")),
                telefono,
                tipoUsuario(rol),
                EstadoUsuario.ACTIVO));
        auditoria.registrar("CREAR_USUARIO", actorId, "Correo: " + email + " | Rol: " + rol, ip);
        return creado;
    }

    @Transactional
    public void actualizarUsuario(
            Integer id, String nombres, String apellidos, String correo, String clave,
            String telefono, String rol, String estado, Integer actorId, String ip) {
        Usuario usuario = usuario(id);
        String email = obligatorio(correo, "Correo");
        if (usuarios.existsByCorreoAndIdNot(email, id)) {
            throw new IllegalArgumentException("El correo ya está registrado por otro usuario.");
        }
        usuario.actualizarAdministracion(
                obligatorio(nombres, "Nombres"), obligatorio(apellidos, "Apellidos"),
                email, telefono, tipoUsuario(rol), estadoUsuario(estado));
        if (clave != null && !clave.isBlank()) {
            usuario.actualizarClave(passwordEncoder.encode(clave.trim()));
        }
        auditoria.registrar("ACTUALIZAR_USUARIO", actorId, "ID usuario: " + id, ip);
    }

    @Transactional
    public void inactivarUsuario(Integer id, Integer actorId, String ip) {
        Usuario usuario = usuario(id);
        usuario.inactivar();
        auditoria.registrar("INACTIVAR_USUARIO", actorId, "ID usuario: " + id, ip);
    }

    @Transactional
    public void activarUsuario(Integer id, Integer actorId, String ip) {
        Usuario usuario = usuario(id);
        usuario.activar();
        auditoria.registrar("ACTIVAR_USUARIO", actorId, "ID usuario: " + id, ip);
    }

    @Transactional
    public void crearMedico(
            Integer usuarioId, Integer especialidadId, Integer consultorioId, String cmp) {
        Usuario usuario = usuario(usuarioId);
        if (usuario.getTipoUsuario() != TipoUsuario.MEDICO) {
            throw new IllegalArgumentException("El usuario seleccionado no tiene rol MÉDICO.");
        }
        if (medicos.findByUsuario_Id(usuarioId).isPresent()) {
            throw new IllegalArgumentException("El usuario ya tiene un perfil médico.");
        }
        medicos.save(new Medico(usuario, especialidad(especialidadId),
                consultorioId == null ? null : consultorio(consultorioId), cmp));
    }

    @Transactional
    public void actualizarMedico(
            Integer id, Integer usuarioId, Integer especialidadId, Integer consultorioId, String cmp) {
        Medico medico = medico(id);
        Usuario usuario = usuario(usuarioId);
        if (usuario.getTipoUsuario() != TipoUsuario.MEDICO) {
            throw new IllegalArgumentException("El usuario seleccionado no tiene rol MÉDICO.");
        }
        medicos.findByUsuario_Id(usuarioId).filter(otro -> !otro.getId().equals(id))
                .ifPresent(otro -> { throw new IllegalArgumentException(
                        "El usuario ya está asignado a otro perfil médico."); });
        medico.actualizar(usuario, especialidad(especialidadId),
                consultorioId == null ? null : consultorio(consultorioId), cmp);
    }

    @Transactional
    public void inactivarMedico(Integer id) {
        medico(id).getUsuario().inactivar();
    }

    @Transactional
    public void activarMedico(Integer id) {
        medico(id).getUsuario().activar();
    }

    @Transactional
    public void crearEspecialidad(String nombre, String descripcion, BigDecimal precio) {
        String titulo = obligatorio(nombre, "Nombre");
        if (especialidades.findByNombreIgnoreCase(titulo).isPresent()) {
            throw new IllegalArgumentException("La especialidad ya existe.");
        }
        especialidades.save(new Especialidad(titulo, descripcion, monto(precio)));
    }

    @Transactional
    public void actualizarEspecialidad(Integer id, String nombre, String descripcion, BigDecimal precio) {
        Especialidad item = especialidad(id);
        String titulo = obligatorio(nombre, "Nombre");
        especialidades.findByNombreIgnoreCase(titulo).filter(otra -> !otra.getId().equals(id))
                .ifPresent(otra -> { throw new IllegalArgumentException(
                        "La especialidad ya existe."); });
        item.actualizar(titulo, descripcion, monto(precio));
    }

    @Transactional
    public void inactivarEspecialidad(Integer id) {
        especialidad(id).inactivar();
    }

    @Transactional
    public void activarEspecialidad(Integer id) {
        especialidad(id).activar();
    }

    @Transactional
    public void crearConsultorio(String nombre, String ubicacion, Integer capacidad, String estado) {
        String titulo = obligatorio(nombre, "Nombre");
        if (consultorios.existsByNombreIgnoreCase(titulo)) {
            throw new IllegalArgumentException("El consultorio ya existe.");
        }
        consultorios.save(new Consultorio(
                titulo, ubicacion, capacidadPositiva(capacidad), estadoConsultorio(estado)));
    }

    @Transactional
    public void actualizarConsultorio(
            Integer id, String nombre, String ubicacion, Integer capacidad, String estado) {
        Consultorio item = consultorio(id);
        String titulo = obligatorio(nombre, "Nombre");
        if (consultorios.existsByNombreIgnoreCaseAndIdNot(titulo, id)) {
            throw new IllegalArgumentException("El consultorio ya existe.");
        }
        item.actualizar(titulo, ubicacion, capacidadPositiva(capacidad), estadoConsultorio(estado));
    }

    @Transactional
    public void deshabilitarConsultorio(Integer id) {
        consultorio(id).deshabilitar();
    }

    @Transactional
    public void habilitarConsultorio(Integer id) {
        consultorio(id).habilitar();
    }

    @Transactional
    public void crearDisponibilidad(
            Integer medicoId, LocalDate fecha, LocalTime inicio, LocalTime fin, String estado) {
        validarRango(fecha, inicio, fin);
        disponibilidades.save(new Disponibilidad(
                medico(medicoId), fecha, inicio, fin, estadoDisponibilidad(estado)));
    }

    @Transactional
    public void actualizarDisponibilidad(
            Integer id, Integer medicoId, LocalDate fecha, LocalTime inicio,
            LocalTime fin, String estado) {
        Disponibilidad slot = disponibilidad(id);
        if ("OCUPADO".equals(slot.getEstado())) {
            throw new IllegalArgumentException("No se puede modificar un horario ocupado.");
        }
        validarRango(fecha, inicio, fin);
        slot.actualizar(medico(medicoId), fecha, inicio, fin, estadoDisponibilidad(estado));
    }

    @Transactional
    public void eliminarDisponibilidad(Integer id) {
        Disponibilidad slot = disponibilidad(id);
        if ("OCUPADO".equals(slot.getEstado())) {
            throw new IllegalArgumentException("No se puede eliminar un horario ocupado.");
        }
        disponibilidades.delete(slot);
    }

    @Transactional
    public void crearCita(
            Integer pacienteId, Integer medicoId, LocalDate fecha, LocalTime hora, String motivo) {
        validarCita(fecha, hora);
        Paciente paciente = require(pacientes.findById(pacienteId), "Paciente no encontrado.");
        citas.save(new Cita(paciente, medico(medicoId), fecha, hora, limitar(motivo, 255)));
    }

    @Transactional
    public void actualizarCita(
            Integer id, Integer pacienteId, Integer medicoId, LocalDate fecha, LocalTime hora,
            String motivo, String estado) {
        Cita cita = cita(id);
        if (historiales.existsByCita_Id(id) && !"ATENDIDA".equals(estado)) {
            throw new IllegalArgumentException("No se puede cambiar el estado de una cita atendida.");
        }
        validarCita(fecha, hora);
        Paciente paciente = require(pacientes.findById(pacienteId), "Paciente no encontrado.");
        cita.actualizar(paciente, medico(medicoId), fecha, hora, limitar(motivo, 255),
                estadoCita(estado));
    }

    @Transactional
    public void eliminarCita(Integer id) {
        if (historiales.existsByCita_Id(id)) {
            throw new IllegalArgumentException(
                    "No se puede eliminar una cita con historia clínica asociada.");
        }
        if (facturas.existsByCita_Id(id)) {
            throw new IllegalArgumentException(
                    "No se puede eliminar una cita con una factura asociada.");
        }
        citas.delete(cita(id));
    }

    @Transactional
    public void anularFactura(Integer id, Integer actorId, String ip) {
        Factura factura = require(facturas.findById(id), "Factura no encontrada.");
        if ("ANULADA".equals(factura.getEstado())) {
            throw new IllegalArgumentException("La factura ya está anulada.");
        }
        factura.anular();
        auditoria.registrar("ANULAR_FACTURA", actorId, "ID factura: " + id, ip);
    }

    @Transactional(readOnly = true)
    public Reporte reportes() {
        Map<String, Long> conteosCitasEspecialidad = longMap(citas.contarPorEspecialidad());
        String especialidadTop = conteosCitasEspecialidad.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .orElse("Sin datos");
        Map<String, Long> citasEspecialidad = new LinkedHashMap<>();
        especialidades.findAll().stream()
                .sorted(Comparator.comparing(Especialidad::getId))
                .forEach(especialidad -> {
                    Long cantidad = conteosCitasEspecialidad.get(especialidad.getNombre());
                    if (cantidad != null) {
                        citasEspecialidad.put(especialidad.getNombre(), cantidad);
                    }
                });
        conteosCitasEspecialidad.forEach(citasEspecialidad::putIfAbsent);
        Map<String, BigDecimal> ingresosEspecialidad = decimalMap(facturas.ingresosPorEspecialidad());
        Map<String, Long> prioridades = longMap(triajes.contarPorPrioridad());
        Map<String, Long> medicosEspecialidad = longMap(medicos.contarPorEspecialidad());
        Map<String, Long> estadosDisponibilidad = longMap(disponibilidades.contarPorEstado());
        Map<String, Long> citasPorMedico = longMap(citas.contarPorMedico());
        Map<String, Long> tendencia = new LinkedHashMap<>();
        longMap(citas.tendenciaMensual()).entrySet().stream()
                .sorted(Comparator.comparing(entry -> YearMonth.parse(entry.getKey())))
                .forEach(entry -> tendencia.put(
                        YearMonth.parse(entry.getKey())
                                .format(DateTimeFormatter.ofPattern("MM/yyyy")),
                        entry.getValue()));
        long totalSlots = estadosDisponibilidad.values().stream().mapToLong(Long::longValue).sum();
        long disponibles = estadosDisponibilidad.getOrDefault("DISPONIBLE", 0L);
        double porcentaje = totalSlots == 0 ? 0
                : Math.round(disponibles * 10000.0 / totalSlots) / 100.0;
        String estado = porcentaje >= 80 ? "Alta disponibilidad"
                : porcentaje >= 50 ? "Disponibilidad moderada" : "Baja disponibilidad";
        long casosCriticos = triajes.countByPrioridadIgnoreCaseIn(List.of("ALTA", "CRITICA"));
        return new Reporte(
                usuarios.count(), medicos.count(), citas.count(), facturas.count(), triajes.count(),
                citasEspecialidad, ingresosEspecialidad, prioridades, medicosEspecialidad,
                estadosDisponibilidad, citasPorMedico, tendencia,
                especialidadTop, primer(citasPorMedico), primer(prioridades),
                porcentaje, estado, casosCriticos, LocalDate.now());
    }

    private static <T> T require(java.util.Optional<T> value, String message) {
        return value.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, message));
    }

    private static String obligatorio(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + " es obligatorio.");
        }
        return value.trim();
    }

    private static TipoUsuario tipoUsuario(String value) {
        try { return TipoUsuario.valueOf(obligatorio(value, "Rol").toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException ex) { throw new IllegalArgumentException("Rol no válido."); }
    }

    private static EstadoUsuario estadoUsuario(String value) {
        try { return EstadoUsuario.valueOf(obligatorio(value, "Estado").toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException ex) { throw new IllegalArgumentException("Estado de usuario no válido."); }
    }

    private static String estadoConsultorio(String value) {
        return dentroDe(value, List.of("ACTIVO", "INACTIVO", "MANTENIMIENTO"), "Estado de consultorio");
    }

    private static String estadoDisponibilidad(String value) {
        return dentroDe(value, ESTADOS_DISPONIBILIDAD, "Estado de disponibilidad");
    }

    private static String estadoCita(String value) {
        return dentroDe(value, ESTADOS_CITA, "Estado de cita");
    }

    private static String dentroDe(String value, List<String> opciones, String label) {
        String normalized = obligatorio(value, label).toUpperCase(Locale.ROOT);
        if (!opciones.contains(normalized)) {
            throw new IllegalArgumentException(label + " no válido.");
        }
        return normalized;
    }

    private static BigDecimal monto(BigDecimal value) {
        if (value == null || value.signum() < 0) {
            throw new IllegalArgumentException("El precio debe ser cero o mayor.");
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static int capacidadPositiva(Integer value) {
        if (value == null || value < 1) {
            throw new IllegalArgumentException("La capacidad debe ser al menos 1.");
        }
        return value;
    }

    private static void validarRango(LocalDate fecha, LocalTime inicio, LocalTime fin) {
        if (fecha == null || inicio == null || fin == null || !inicio.isBefore(fin)) {
            throw new IllegalArgumentException("La fecha y un rango horario válido son obligatorios.");
        }
    }

    private static void validarCita(LocalDate fecha, LocalTime hora) {
        if (fecha == null || hora == null) {
            throw new IllegalArgumentException("La fecha y hora de la cita son obligatorias.");
        }
    }

    private static String limitar(String value, int max) {
        if (value == null) return "";
        return value.length() <= max ? value : value.substring(0, max);
    }

    private static Map<String, Long> longMap(List<Object[]> rows) {
        Map<String, Long> result = new LinkedHashMap<>();
        rows.forEach(row -> result.put(String.valueOf(row[0]), ((Number) row[1]).longValue()));
        return result;
    }

    private static Map<String, BigDecimal> decimalMap(List<Object[]> rows) {
        Map<String, BigDecimal> result = new LinkedHashMap<>();
        rows.forEach(row -> result.put(String.valueOf(row[0]), new BigDecimal(row[1].toString())));
        return result;
    }

    private static String primer(Map<String, ?> map) {
        return map.keySet().stream().findFirst().orElse("Sin datos");
    }

    public record Reporte(
            long totalUsuarios, long totalMedicos, long totalCitas, long totalFacturas,
            long totalTriajes, Map<String, Long> citasEspecialidad,
            Map<String, BigDecimal> ingresosEspecialidad, Map<String, Long> triajesPrioridad,
            Map<String, Long> medicosEspecialidad, Map<String, Long> disponibilidadEstados,
            Map<String, Long> citasMedico, Map<String, Long> tendenciaCitas,
            String especialidadTop, String medicoTop, String prioridadTop,
            double disponibilidad, String estadoDisponibilidad, long casosCriticos,
            LocalDate fechaActualizacion) {}
}

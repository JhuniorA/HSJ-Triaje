package com.hospital.sanjose.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hospital.sanjose.model.LogSistema;
import com.hospital.sanjose.model.Usuario;
import com.hospital.sanjose.repository.LogSistemaRepository;
import com.hospital.sanjose.repository.UsuarioRepository;

import jakarta.persistence.criteria.JoinType;

@Service
public class AuditoriaService {
    private static final DateTimeFormatter FECHA_FORMATO =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    private final LogSistemaRepository logs;
    private final UsuarioRepository usuarios;

    public AuditoriaService(
            LogSistemaRepository logs,
            UsuarioRepository usuarios) {
        this.logs = logs;
        this.usuarios = usuarios;
    }

    @Transactional
    public void registrar(
            String accion, Integer idUsuario, String detalle, String ip) {
        Usuario usuario = idUsuario == null
                ? null
                : usuarios.findById(idUsuario).orElse(null);
        logs.save(new LogSistema(
                usuario,
                limitar(accion, 100),
                limitar(detalle == null ? "" : detalle, 500),
                limitar(ip, 45)));
    }

    @Transactional(readOnly = true)
    public AuditoriaResponse consultar(
            String accion, String usuario, LocalDate fecha) {
        String accionFiltro = normalizar(accion, true);
        String usuarioFiltro = normalizar(usuario, false);

        Specification<LogSistema> filtro = (root, query, cb) -> {
            var predicates = cb.conjunction();
            if (accionFiltro != null) {
                predicates = cb.and(predicates, cb.like(
                        cb.upper(root.get("accion")), "%" + accionFiltro + "%"));
            }
            if (usuarioFiltro != null) {
                var user = root.join("usuario", JoinType.LEFT);
                var nombres = cb.lower(cb.concat(
                        cb.concat(user.get("nombres"), " "), user.get("apellidos")));
                var correo = cb.lower(user.get("correo"));
                predicates = cb.and(predicates, cb.or(
                        cb.like(nombres, "%" + usuarioFiltro + "%"),
                        cb.like(correo, "%" + usuarioFiltro + "%")));
            }
            if (fecha != null) {
                LocalDateTime inicio = fecha.atStartOfDay();
                LocalDateTime fin = fecha.plusDays(1).atStartOfDay();
                predicates = cb.and(predicates,
                        cb.greaterThanOrEqualTo(root.get("fecha"), inicio),
                        cb.lessThan(root.get("fecha"), fin));
            }
            return predicates;
        };

        List<LogResponse> resultados = logs.findAll(
                        filtro,
                        PageRequest.of(0, 200, Sort.by(Sort.Direction.DESC, "fecha")))
                .stream()
                .map(AuditoriaService::aResponse)
                .toList();

        LocalDate hoy = LocalDate.now();
        List<AccionResponse> acciones = logs.contarAcciones().stream()
                .limit(5)
                .map(item -> new AccionResponse(item.getAccion(), item.getTotal()))
                .toList();

        return new AuditoriaResponse(
                resultados,
                logs.count(),
                logs.contarEnRango(hoy.atStartOfDay(), hoy.plusDays(1).atStartOfDay()),
                acciones,
                accionFiltro == null ? "" : accionFiltro,
                usuarioFiltro == null ? "" : usuarioFiltro,
                fecha == null ? "" : fecha.toString());
    }

    private static LogResponse aResponse(LogSistema log) {
        Usuario usuario = log.getUsuario();
        String nombre = usuario == null
                ? "Anónimo"
                : (usuario.getNombres() + " " + usuario.getApellidos()).trim();
        String rol = usuario == null ? "—" : usuario.getTipoUsuario().name();
        return new LogResponse(
                log.getId(),
                log.getFecha() == null ? "" : FECHA_FORMATO.format(log.getFecha()),
                log.getAccion(),
                nombre,
                rol,
                log.getIp() == null ? "—" : log.getIp(),
                log.getDetalle() == null || log.getDetalle().isBlank()
                        ? "—"
                        : log.getDetalle());
    }

    private static String normalizar(String value, boolean uppercase) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        return uppercase
                ? trimmed.toUpperCase(Locale.ROOT)
                : trimmed.toLowerCase(Locale.ROOT);
    }

    private static String limitar(String value, int maxLength) {
        if (value == null) {
            return "";
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    public record LogResponse(
            Integer id,
            String fecha,
            String accion,
            String usuario,
            String rol,
            String ip,
            String detalle) {}

    public record AccionResponse(String accion, long total) {}

    public record AuditoriaResponse(
            List<LogResponse> logs,
            long total,
            long hoy,
            List<AccionResponse> topAcciones,
            String filtroAccion,
            String filtroUsuario,
            String filtroFecha) {}
}

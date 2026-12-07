package com.hospital.sanjose.service;

import java.time.format.DateTimeFormatter;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hospital.sanjose.model.Notificacion;
import com.hospital.sanjose.repository.NotificacionRepository;

@Service
public class NotificacionService {
    private static final DateTimeFormatter FECHA_FORMATO =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final NotificacionRepository repository;

    public NotificacionService(NotificacionRepository repository) {
        this.repository = repository;
    }

    @Transactional
    public void crear(Integer idUsuario, String mensaje, String tipo) {
        repository.save(new Notificacion(idUsuario, mensaje, tipo));
    }

    @Transactional(readOnly = true)
    public long contarNoLeidas(Integer idUsuario) {
        return repository.countByIdUsuarioAndLeidaFalse(idUsuario);
    }

    @Transactional(readOnly = true)
    public List<NotificacionResponse> listarRecientes(Integer idUsuario) {
        return repository.findTop10ByIdUsuarioOrderByFechaDesc(idUsuario).stream()
                .map(NotificacionService::aResponse)
                .toList();
    }

    @Transactional
    public void marcarLeida(Integer idNotificacion, Integer idUsuario) {
        repository.marcarLeida(idNotificacion, idUsuario);
    }

    @Transactional
    public void marcarTodasLeidas(Integer idUsuario) {
        repository.marcarTodasLeidas(idUsuario);
    }

    private static NotificacionResponse aResponse(Notificacion notificacion) {
        String fecha = notificacion.getFecha() == null
                ? ""
                : FECHA_FORMATO.format(notificacion.getFecha());
        return new NotificacionResponse(
                notificacion.getId(),
                notificacion.getMensaje(),
                notificacion.getTipo(),
                notificacion.isLeida(),
                fecha);
    }

    public record NotificacionResponse(
            Integer id,
            String mensaje,
            String tipo,
            boolean leida,
            String fecha) {}
}

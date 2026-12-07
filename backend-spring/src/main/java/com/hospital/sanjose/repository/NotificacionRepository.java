package com.hospital.sanjose.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.hospital.sanjose.model.Notificacion;

public interface NotificacionRepository extends JpaRepository<Notificacion, Integer> {
    long countByIdUsuarioAndLeidaFalse(Integer idUsuario);

    List<Notificacion> findTop10ByIdUsuarioOrderByFechaDesc(Integer idUsuario);

    @Modifying
    @Query("""
            update Notificacion n
            set n.leida = true
            where n.id = :id and n.idUsuario = :idUsuario
            """)
    int marcarLeida(
            @Param("id") Integer id,
            @Param("idUsuario") Integer idUsuario);

    @Modifying
    @Query("""
            update Notificacion n
            set n.leida = true
            where n.idUsuario = :idUsuario and n.leida = false
            """)
    int marcarTodasLeidas(@Param("idUsuario") Integer idUsuario);
}

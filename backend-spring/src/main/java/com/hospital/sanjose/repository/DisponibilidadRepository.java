package com.hospital.sanjose.repository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.hospital.sanjose.model.Disponibilidad;

public interface DisponibilidadRepository extends JpaRepository<Disponibilidad, Integer> {
    @EntityGraph(attributePaths = {"medico", "medico.usuario"})
    Optional<Disponibilidad> findDetalleById(Integer id);

    @EntityGraph(attributePaths = {"medico", "medico.usuario"})
    List<Disponibilidad> findAllByOrderByFechaDesc();

    @Query("select d.estado, count(d) from Disponibilidad d group by d.estado")
    List<Object[]> contarPorEstado();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select d from Disponibilidad d
            where d.id = :id and d.estado = 'DISPONIBLE'
            """)
    Optional<Disponibilidad> buscarDisponibleParaReserva(@Param("id") Integer id);

    List<Disponibilidad> findByMedico_Especialidad_IdAndEstadoAndFechaGreaterThanEqualOrderByFechaAscHoraInicioAsc(
            Integer especialidadId, String estado, LocalDate desde);

    List<Disponibilidad> findByMedico_IdOrderByFechaAscHoraInicioAsc(Integer medicoId);

    Optional<Disponibilidad> findFirstByMedico_IdAndFechaAndHoraInicio(
            Integer medicoId, LocalDate fecha, LocalTime horaInicio);
}

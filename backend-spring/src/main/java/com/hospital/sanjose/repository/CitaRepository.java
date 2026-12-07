package com.hospital.sanjose.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.hospital.sanjose.model.Cita;

public interface CitaRepository extends JpaRepository<Cita, Integer> {
    @EntityGraph(attributePaths = {
            "paciente", "paciente.usuario", "medico", "medico.usuario", "medico.especialidad"
    })
    Optional<Cita> findDetalleById(Integer id);

    @EntityGraph(attributePaths = {
            "paciente", "paciente.usuario", "medico", "medico.usuario", "medico.especialidad"
    })
    List<Cita> findAllByOrderByIdAsc();

    List<Cita> findByPaciente_IdOrderByFechaCitaDesc(Integer pacienteId);

    List<Cita> findByMedico_IdOrderByFechaCitaDesc(Integer medicoId);

    List<Cita> findByMedico_IdAndFechaCitaGreaterThanEqualOrderByFechaCitaAscHoraCitaAsc(
            Integer medicoId, LocalDate desde);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Cita c where c.id = :id and c.paciente.id = :pacienteId")
    Optional<Cita> buscarDePaciente(
            @Param("id") Integer id, @Param("pacienteId") Integer pacienteId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Cita c where c.id = :id and c.medico.id = :medicoId")
    Optional<Cita> buscarDeMedico(
            @Param("id") Integer id, @Param("medicoId") Integer medicoId);

    @Query("""
            select e.nombre, count(c)
            from Cita c join c.medico m join m.especialidad e
            group by e.nombre order by count(c) desc
            """)
    List<Object[]> contarPorEspecialidad();

    @Query("""
            select concat(u.nombres, ' ', u.apellidos), count(c)
            from Cita c join c.medico m join m.usuario u
            group by u.nombres, u.apellidos order by count(c) desc
            """)
    List<Object[]> contarPorMedico();

    @Query("""
            select function('date_format', c.fechaCita, '%Y-%m'), count(c)
            from Cita c group by function('date_format', c.fechaCita, '%Y-%m')
            order by function('date_format', c.fechaCita, '%Y-%m')
            """)
    List<Object[]> tendenciaMensual();
}

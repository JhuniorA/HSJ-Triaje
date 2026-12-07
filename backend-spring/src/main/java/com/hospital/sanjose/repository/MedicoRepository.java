package com.hospital.sanjose.repository;

import java.util.Optional;
import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.hospital.sanjose.model.Medico;

public interface MedicoRepository extends JpaRepository<Medico, Integer> {
    Optional<Medico> findByUsuario_Id(Integer usuarioId);

    @EntityGraph(attributePaths = {"usuario", "especialidad", "consultorio"})
    Optional<Medico> findDetalleById(Integer id);

    @EntityGraph(attributePaths = {"usuario", "especialidad", "consultorio"})
    List<Medico> findAllByOrderByIdAsc();

    @Query("""
            select e.nombre, count(m)
            from Medico m join m.especialidad e
            group by e.nombre order by count(m) desc
            """)
    List<Object[]> contarPorEspecialidad();
}

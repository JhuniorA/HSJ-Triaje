package com.hospital.sanjose.repository;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.hospital.sanjose.model.HistorialCita;

public interface HistorialCitaRepository extends JpaRepository<HistorialCita, Integer> {
    boolean existsByCita_Id(Integer citaId);

    @EntityGraph(attributePaths = {"cita"})
    List<HistorialCita> findAllByCita_Paciente_IdOrderByCita_FechaCitaDesc(
            Integer pacienteId);
}

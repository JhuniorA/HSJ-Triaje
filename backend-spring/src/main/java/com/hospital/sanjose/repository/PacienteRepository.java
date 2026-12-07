package com.hospital.sanjose.repository;

import java.util.Optional;
import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.hospital.sanjose.model.Paciente;

public interface PacienteRepository extends JpaRepository<Paciente, Integer> {
    Optional<Paciente> findByUsuario_Id(Integer usuarioId);

    @EntityGraph(attributePaths = {"usuario"})
    List<Paciente> findAllByOrderByIdAsc();
}

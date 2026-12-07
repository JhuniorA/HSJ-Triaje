package com.hospital.sanjose.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.hospital.sanjose.model.Consultorio;

public interface ConsultorioRepository extends JpaRepository<Consultorio, Integer> {
    boolean existsByNombreIgnoreCase(String nombre);
    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Integer id);
}

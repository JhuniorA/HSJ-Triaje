package com.hospital.sanjose.repository;

import java.sql.Date;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import com.hospital.sanjose.dto.PerfilResponse.DatosMedico;
import com.hospital.sanjose.dto.PerfilResponse.DatosPaciente;

@Repository
public class PerfilRepository {
    private final JdbcTemplate jdbc;

    public PerfilRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<DatosPaciente> buscarDatosPaciente(Integer userId) {
        return jdbc.query("""
                SELECT dni, fecha_nacimiento, sexo, direccion, tipo_seguro, nro_seguro
                FROM paciente
                WHERE id_usuario = ?
                """, resultSet -> resultSet.next()
                ? Optional.of(new DatosPaciente(
                        resultSet.getString("dni"),
                        Optional.ofNullable(resultSet.getDate("fecha_nacimiento"))
                                .map(Date::toLocalDate)
                                .orElse(null),
                        resultSet.getString("sexo"),
                        resultSet.getString("direccion"),
                        resultSet.getString("tipo_seguro"),
                        resultSet.getString("nro_seguro")))
                : Optional.empty(), userId);
    }

    public Optional<DatosMedico> buscarDatosMedico(Integer userId) {
        return jdbc.query("""
                SELECT m.cmp, e.nombre AS especialidad, c.nombre AS consultorio
                FROM medico m
                LEFT JOIN especialidad e ON e.id_especialidad = m.id_especialidad
                LEFT JOIN consultorio c ON c.id_consultorio = m.id_consultorio
                WHERE m.id_usuario = ?
                """, resultSet -> resultSet.next()
                ? Optional.of(new DatosMedico(
                        resultSet.getString("cmp"),
                        resultSet.getString("especialidad"),
                        resultSet.getString("consultorio")))
                : Optional.empty(), userId);
    }

    public int actualizarDatosPaciente(Integer userId, String direccion, String numeroSeguro) {
        return jdbc.update("""
                UPDATE paciente
                SET direccion = ?, nro_seguro = ?
                WHERE id_usuario = ?
                """, direccion, numeroSeguro, userId);
    }
}

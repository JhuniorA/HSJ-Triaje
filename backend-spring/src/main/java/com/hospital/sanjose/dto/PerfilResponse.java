package com.hospital.sanjose.dto;

import java.time.LocalDate;

public record PerfilResponse(
        Integer id,
        String nombres,
        String apellidos,
        String correo,
        String telefono,
        String tipoUsuario,
        String estado,
        DatosPaciente paciente,
        DatosMedico medico) {

    public record DatosPaciente(
            String dni,
            LocalDate fechaNacimiento,
            String sexo,
            String direccion,
            String tipoSeguro,
            String numeroSeguro) {}

    public record DatosMedico(
            String cmp,
            String especialidad,
            String consultorio) {}
}

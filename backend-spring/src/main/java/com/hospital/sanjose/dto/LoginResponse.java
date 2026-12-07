package com.hospital.sanjose.dto;

public record LoginResponse(
        Integer id,
        String nombres,
        String correo,
        String rol) {}

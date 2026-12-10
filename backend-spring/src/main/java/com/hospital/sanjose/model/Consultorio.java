package com.hospital.sanjose.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "consultorio")
public class Consultorio {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_consultorio")
    private Integer id;

    @Column(name = "nombre", nullable = false, length = 100)
    private String nombre;

    @Column(name = "ubicacion", length = 150)
    private String ubicacion;

    @Column(name = "capacidad")
    private Integer capacidad;

    @Column(name = "estado", columnDefinition = "ENUM('ACTIVO','INACTIVO','MANTENIMIENTO')")
    private String estado;

    protected Consultorio() {}

    public Consultorio(String nombre, String ubicacion, Integer capacidad, String estado) {
        this.nombre = nombre;
        this.ubicacion = ubicacion;
        this.capacidad = capacidad;
        this.estado = estado;
    }

    public Integer getId() { return id; }
    public String getNombre() { return nombre; }
    public String getUbicacion() { return ubicacion; }
    public Integer getCapacidad() { return capacidad; }
    public String getEstado() { return estado; }

    public void deshabilitar() { this.estado = "INACTIVO"; }
    public void habilitar() { this.estado = "ACTIVO"; }

    public void actualizar(String nombre, String ubicacion, Integer capacidad, String estado) {
        this.nombre = nombre;
        this.ubicacion = ubicacion;
        this.capacidad = capacidad;
        this.estado = estado;
    }
}

package com.hospital.sanjose.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;

@Entity
@Table(name = "especialidad")
public class Especialidad {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_especialidad")
    private Integer id;

    @Column(name = "nombre", nullable = false, length = 100)
    private String nombre;

    @Column(name = "descripcion", length = 200)
    private String descripcion;

    @Column(name = "precio_base", precision = 10, scale = 2)
    private BigDecimal precioBase;

    @Column(name = "estado", nullable = false, columnDefinition = "ENUM('ACTIVO','INACTIVO')")
    private String estado = "ACTIVO";

    protected Especialidad() {}

    public Especialidad(String nombre) {
        this.nombre = nombre;
    }

    public Especialidad(String nombre, String descripcion, BigDecimal precioBase) {
        this.nombre = nombre;
        this.descripcion = descripcion;
        this.precioBase = precioBase;
    }

    public Integer getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public String getDescripcion() {
        return descripcion;
    }

    public BigDecimal getPrecioBase() {
        return precioBase;
    }

    public String getEstado() {
        return estado;
    }

    public void inactivar() {
        this.estado = "INACTIVO";
    }

    public void activar() {
        this.estado = "ACTIVO";
    }

    public void actualizar(String nombre, String descripcion, BigDecimal precioBase) {
        this.nombre = nombre;
        this.descripcion = descripcion;
        this.precioBase = precioBase;
    }
}

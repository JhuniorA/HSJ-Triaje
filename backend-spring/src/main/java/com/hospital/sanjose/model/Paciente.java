package com.hospital.sanjose.model;

import java.time.LocalDate;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Column;

@Entity
@Table(name = "paciente")
public class Paciente {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_paciente")
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario", nullable = false)
    private Usuario usuario;

    @Column(name = "dni", length = 15)
    private String dni;

    @Column(name = "fecha_nacimiento")
    private LocalDate fechaNacimiento;

    @Column(name = "sexo", columnDefinition = "ENUM('MASCULINO','FEMENINO','OTRO')")
    private String sexo;

    @Column(name = "direccion", length = 200)
    private String direccion;

    @Column(name = "tipo_seguro",
            columnDefinition = "ENUM('SIS','PARTICULAR')")
    private String tipoSeguro;

    @Column(name = "nro_seguro", length = 50)
    private String nroSeguro;

    protected Paciente() {}

    public Paciente(Usuario usuario) {
        this.usuario = usuario;
    }

    public Paciente(
            Usuario usuario,
            String dni,
            LocalDate fechaNacimiento,
            String sexo,
            String direccion,
            String tipoSeguro,
            String nroSeguro) {
        this.usuario = usuario;
        this.dni = dni;
        this.fechaNacimiento = fechaNacimiento;
        this.sexo = sexo;
        this.direccion = direccion;
        this.tipoSeguro = tipoSeguro;
        this.nroSeguro = nroSeguro;
    }

    public Integer getId() {
        return id;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public String getDni() {
        return dni;
    }

    public LocalDate getFechaNacimiento() {
        return fechaNacimiento;
    }

    public String getSexo() {
        return sexo;
    }

    public String getDireccion() {
        return direccion;
    }

    public String getTipoSeguro() {
        return tipoSeguro;
    }

    public String getNroSeguro() {
        return nroSeguro;
    }
}

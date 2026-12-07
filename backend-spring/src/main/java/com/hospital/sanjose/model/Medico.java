package com.hospital.sanjose.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Column;

@Entity
@Table(name = "medico")
public class Medico {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_medico")
    private Integer id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_usuario", nullable = false)
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_especialidad", nullable = false)
    private Especialidad especialidad;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_consultorio")
    private Consultorio consultorio;

    @Column(name = "cmp", length = 30)
    private String cmp;

    protected Medico() {}

    public Medico(Usuario usuario, Especialidad especialidad, Consultorio consultorio, String cmp) {
        this.usuario = usuario;
        this.especialidad = especialidad;
        this.consultorio = consultorio;
        this.cmp = cmp;
    }

    public Integer getId() {
        return id;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public Especialidad getEspecialidad() {
        return especialidad;
    }

    public Consultorio getConsultorio() {
        return consultorio;
    }

    public String getCmp() {
        return cmp;
    }

    public void actualizar(
            Usuario usuario, Especialidad especialidad, Consultorio consultorio, String cmp) {
        this.usuario = usuario;
        this.especialidad = especialidad;
        this.consultorio = consultorio;
        this.cmp = cmp;
    }
}

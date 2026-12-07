package com.hospital.sanjose.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "triaje_chatbot")
public class TriajeChatbot {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_triaje")
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_paciente", nullable = false)
    private Paciente paciente;

    @Lob
    @Column(name = "transcripcion_raw", nullable = false, columnDefinition = "LONGTEXT")
    private String transcripcion;

    @Column(name = "sintomas_clave", length = 500)
    private String sintomasClave;

    @Column(name = "prioridad_ia", nullable = false, length = 20)
    private String prioridad;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recomendacion_especialidad")
    private Especialidad recomendacionEspecialidad;

    @Column(name = "fecha_interaccion", insertable = false, updatable = false)
    private LocalDateTime fechaInteraccion;

    protected TriajeChatbot() {}

    public TriajeChatbot(
            Paciente paciente,
            String transcripcion,
            String sintomasClave,
            String prioridad,
            Especialidad recomendacionEspecialidad) {
        this.paciente = paciente;
        this.transcripcion = transcripcion;
        this.sintomasClave = sintomasClave;
        this.prioridad = prioridad;
        this.recomendacionEspecialidad = recomendacionEspecialidad;
    }

    public Integer getId() {
        return id;
    }

    public Paciente getPaciente() {
        return paciente;
    }

    public String getTranscripcion() {
        return transcripcion;
    }

    public String getSintomasClave() {
        return sintomasClave;
    }

    public String getPrioridad() {
        return prioridad;
    }

    public Especialidad getRecomendacionEspecialidad() {
        return recomendacionEspecialidad;
    }

    public LocalDateTime getFechaInteraccion() {
        return fechaInteraccion;
    }
}

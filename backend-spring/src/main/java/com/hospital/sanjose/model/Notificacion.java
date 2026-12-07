package com.hospital.sanjose.model;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "notificacion")
public class Notificacion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_notificacion")
    private Integer id;

    @Column(name = "id_usuario", nullable = false)
    private Integer idUsuario;

    @Column(name = "mensaje", nullable = false, length = 300)
    private String mensaje;

    @Column(name = "tipo", nullable = false, length = 30)
    private String tipo;

    @Column(name = "leida", nullable = false)
    private boolean leida;

    @Column(name = "fecha", insertable = false, updatable = false)
    private LocalDateTime fecha;

    protected Notificacion() {}

    public Notificacion(Integer idUsuario, String mensaje, String tipo) {
        this.idUsuario = idUsuario;
        this.mensaje = mensaje.length() <= 300 ? mensaje : mensaje.substring(0, 300);
        this.tipo = tipo;
        this.leida = false;
    }

    public Integer getId() {
        return id;
    }

    public Integer getIdUsuario() {
        return idUsuario;
    }

    public String getMensaje() {
        return mensaje;
    }

    public String getTipo() {
        return tipo;
    }

    public boolean isLeida() {
        return leida;
    }

    public LocalDateTime getFecha() {
        return fecha;
    }
}

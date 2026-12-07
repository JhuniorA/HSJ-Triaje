package com.hospital.sanjose.model;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "factura")
public class Factura {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_factura")
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_cita", nullable = false)
    private Cita cita;

    @Column(name = "fecha_factura", nullable = false)
    private LocalDate fechaFactura;

    @Column(name = "tipo_cobertura", nullable = false,
            columnDefinition = "ENUM('SIS','PARTICULAR')")
    private String tipoCobertura;

    @Column(name = "monto_total", nullable = false, precision = 10, scale = 2)
    private BigDecimal montoTotal;

    @Column(name = "monto_cubierto", precision = 10, scale = 2)
    private BigDecimal montoCubierto;

    @Column(name = "monto_paciente", nullable = false, precision = 10, scale = 2)
    private BigDecimal montoPaciente;

    @Column(name = "estado", columnDefinition = "ENUM('PENDIENTE','PAGADA','ANULADA')")
    private String estado;

    protected Factura() {}

    public Factura(
            Cita cita, LocalDate fechaFactura, String tipoCobertura, BigDecimal montoTotal,
            BigDecimal montoCubierto, BigDecimal montoPaciente, String estado) {
        this.cita = cita;
        this.fechaFactura = fechaFactura;
        this.tipoCobertura = tipoCobertura;
        this.montoTotal = montoTotal;
        this.montoCubierto = montoCubierto;
        this.montoPaciente = montoPaciente;
        this.estado = estado;
    }

    public Integer getId() { return id; }
    public Cita getCita() { return cita; }
    public LocalDate getFechaFactura() { return fechaFactura; }
    public String getTipoCobertura() { return tipoCobertura; }
    public BigDecimal getMontoTotal() { return montoTotal; }
    public BigDecimal getMontoCubierto() { return montoCubierto; }
    public BigDecimal getMontoPaciente() { return montoPaciente; }
    public String getEstado() { return estado; }

    public void anular() {
        this.estado = "ANULADA";
    }
}

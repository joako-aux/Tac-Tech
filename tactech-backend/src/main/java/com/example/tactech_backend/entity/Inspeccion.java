package com.example.tactech_backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/**
 * Fiscalizacion en terreno de un trabajo: el inspector va al lugar, registra SU ubicacion
 * y la compara con la ubicacion del reporte del tecnico (la guia). La distancia entre
 * ambas queda guardada para que el administrador la revise.
 */
@Entity
@Table(name = "inspecciones")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Inspeccion {

    /** UUID generado por la app (igual que tickets y guias): permite crearla sin conexion. */
    @Id
    @Column(length = 36)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_id", nullable = false)
    @ToString.Exclude
    private Ticket ticket;

    /** Reporte del tecnico con el que se compara la ubicacion. Puede faltar si aun no hay reportes. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "guia_id")
    @ToString.Exclude
    private Guia guia;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inspector_id", nullable = false)
    @ToString.Exclude
    private Usuario inspector;

    @Column(nullable = false, length = 120)
    private String inspectorCorreo;

    /** Correo del administrador que la encargo; null = el inspector la eligio libremente. */
    @Column(length = 120)
    private String asignadaPor;

    /** Motivo del encargo (urgencia, reclamo del cliente...). */
    @Column(length = 300)
    private String motivo;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private EstadoInspeccion estado;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 20)
    private ResultadoInspeccion resultado;

    @Column(length = 500)
    private String comentario;

    /** Foto tomada por el inspector como evidencia. */
    @Column(length = 500)
    private String fotoUri;

    /** Ubicacion del inspector al fiscalizar. */
    private Double latitud;

    private Double longitud;

    /** Metros entre la ubicacion del inspector y la del reporte del tecnico. */
    private Double distanciaMetros;

    @Column(nullable = false)
    private LocalDateTime fechaAsignacion;

    private LocalDateTime fechaInspeccion;

    @Column(nullable = false)
    private LocalDateTime fechaActualizacion;
}

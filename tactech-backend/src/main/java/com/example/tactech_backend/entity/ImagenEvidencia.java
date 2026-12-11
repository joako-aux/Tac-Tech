package com.example.tactech_backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Imagen de una evidencia (foto de un reporte del tecnico o de una inspeccion), guardada en
 * MySQL para que se vea desde cualquier telefono. El id es el mismo de la foto en la app:
 * el id de la FotoGuia o el id de la inspeccion.
 */
@Entity
@Table(name = "imagenes_evidencia")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ImagenEvidencia {

    @Id
    @Column(length = 36)
    private String id;

    @Lob
    @Column(nullable = false, columnDefinition = "LONGBLOB")
    private byte[] imagen;

    @Column(nullable = false)
    private LocalDateTime fechaSubida;
}

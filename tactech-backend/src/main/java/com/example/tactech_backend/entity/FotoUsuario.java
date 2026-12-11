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
 * Foto de perfil de un usuario, guardada en la base de datos (JPEG comprimido por la app).
 * Va en su propia tabla para no cargar la imagen cada vez que se lista a los usuarios.
 */
@Entity
@Table(name = "fotos_usuario")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class FotoUsuario {

    /** Mismo id del usuario: una foto por usuario. */
    @Id
    private Long usuarioId;

    @Lob
    @Column(nullable = false, columnDefinition = "LONGBLOB")
    private byte[] imagen;

    @Column(nullable = false)
    private LocalDateTime fechaActualizacion;
}

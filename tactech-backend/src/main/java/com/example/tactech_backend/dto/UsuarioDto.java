package com.example.tactech_backend.dto;

import com.example.tactech_backend.entity.EstadoCuenta;
import com.example.tactech_backend.entity.Rol;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Respuesta con los datos publicos de un usuario. Nunca incluye la clave. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UsuarioDto {
    private Long id;
    private String nombre;
    private String correo;
    private Rol rol;
    private boolean activo;
    private Long empresaId;
    private String empresaNombre;
    /** Pregunta de seguridad (sin la respuesta). null si el usuario aun no la define. */
    private String preguntaSeguridad;
    /** PENDIENTE o ACTIVA. */
    private EstadoCuenta estadoCuenta;
    /** Administrador principal (no se elimina ni se desactiva). */
    private boolean principal;
    /** Puede aprobar registros de usuarios. */
    private boolean puedeAprobar;
    /** Debe cambiar su clave al ingresar (la puso el administrador). */
    private boolean claveTemporal;
    /** Fecha ISO de la ultima foto de perfil, o null si no tiene. La app la usa para refrescar la imagen. */
    private String fotoActualizada;
}

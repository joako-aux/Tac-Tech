package com.example.tactech_backend.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

/** Usuarios de los 4 roles. La clave y la respuesta de seguridad se guardan encriptadas con BCrypt. */
@Entity
@Table(name = "usuarios")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 80)
    private String nombre;

    @Column(nullable = false, unique = true, length = 120)
    private String correo;

    /** Hash BCrypt, nunca el texto plano. */
    @Column(nullable = false, length = 100)
    private String clave;

    /** Texto (VARCHAR) y no ENUM de MySQL: asi agregar un rol nuevo no exige cambiar la columna. */
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private Rol rol;

    @Builder.Default
    @Column(nullable = false)
    private boolean activo = true;

    /** Solo los usuarios con rol CLIENTE pertenecen a una empresa. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "empresa_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private Empresa empresa;

    /** Pregunta para recuperar la contraseña sin servicio de correo. Opcional. */
    @Column(length = 120)
    private String preguntaSeguridad;

    /** Hash BCrypt de la respuesta (normalizada en minusculas y sin espacios extremos). */
    @Column(length = 100)
    private String respuestaSeguridad;

    /** PENDIENTE si se registro solo y espera aprobacion; null o ACTIVA si puede ingresar. */
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 20)
    private EstadoCuenta estadoCuenta;

    /** Administrador principal: no se puede eliminar, desactivar ni cambiar de rol. */
    private Boolean principal;

    /** Administrador con permiso para aprobar registros (se lo otorga el principal). */
    private Boolean puedeAprobar;

    /** La clave la puso el administrador: el usuario debe cambiarla al ingresar. */
    private Boolean claveTemporal;

    /** Cuando cambio la foto de perfil por ultima vez (null = sin foto). La imagen esta en FotoUsuario. */
    private LocalDateTime fotoActualizada;

    public boolean esPrincipal() {
        return Boolean.TRUE.equals(principal);
    }

    public boolean estaPendiente() {
        return estadoCuenta == EstadoCuenta.PENDIENTE;
    }

    /** El principal siempre puede aprobar; otro administrador solo si tiene el permiso. */
    public boolean puedeAprobarUsuarios() {
        return rol == Rol.ADMINISTRADOR && activo && !estaPendiente()
                && (esPrincipal() || Boolean.TRUE.equals(puedeAprobar));
    }
}

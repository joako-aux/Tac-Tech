package com.example.tactech_backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * "Mi perfil": cada usuario cambia sus propios datos. Siempre debe enviar su clave actual,
 * que el servidor verifica antes de aplicar cualquier cambio. El correo no se cambia.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PerfilRequest {

    @NotBlank(message = "El correo es obligatorio")
    @Email(message = "El correo no tiene un formato valido")
    private String correo;

    @NotBlank(message = "La clave actual es obligatoria")
    private String claveActual;

    @NotBlank(message = "El nombre es obligatorio")
    @Size(min = 3, max = 80, message = "El nombre debe tener entre 3 y 80 caracteres")
    private String nombre;

    /** Opcional: vacia o null = no cambiar la clave. */
    @Size(max = 60, message = "La clave admite hasta 60 caracteres")
    private String claveNueva;

    /** Opcional: si viene, se reemplaza la pregunta y su respuesta. */
    @Size(max = 120, message = "La pregunta admite hasta 120 caracteres")
    private String preguntaSeguridad;

    @Size(max = 60, message = "La respuesta admite hasta 60 caracteres")
    private String respuestaSeguridad;
}

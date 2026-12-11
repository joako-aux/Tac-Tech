package com.example.tactech_backend.dto;

import com.example.tactech_backend.entity.Rol;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Registro publico desde la pantalla de inicio. Cualquier rol puede pedir una cuenta, pero
 * queda PENDIENTE hasta que un administrador con permiso la apruebe.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RegistroRequest {

    @NotBlank(message = "El nombre es obligatorio")
    @Size(min = 3, max = 80, message = "El nombre debe tener entre 3 y 80 caracteres")
    private String nombre;

    @NotBlank(message = "El correo es obligatorio")
    @Email(message = "El correo no tiene un formato valido")
    private String correo;

    @NotBlank(message = "La clave es obligatoria")
    @Size(min = 6, max = 60, message = "La clave debe tener entre 6 y 60 caracteres")
    private String clave;

    @NotNull(message = "El rol es obligatorio")
    private Rol rol;

    /** Obligatoria si el rol es CLIENTE. */
    private Long empresaId;

    @NotBlank(message = "La pregunta de seguridad es obligatoria")
    @Size(max = 120, message = "La pregunta no puede superar 120 caracteres")
    private String preguntaSeguridad;

    @NotBlank(message = "La respuesta de seguridad es obligatoria")
    @Size(max = 100, message = "La respuesta no puede superar 100 caracteres")
    private String respuestaSeguridad;
}

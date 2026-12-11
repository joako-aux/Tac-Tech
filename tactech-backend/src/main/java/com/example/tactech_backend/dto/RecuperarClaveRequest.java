package com.example.tactech_backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Segundo paso de la recuperacion: respuesta de seguridad y nueva contraseña. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RecuperarClaveRequest {

    @NotBlank(message = "El correo es obligatorio")
    @Email(message = "El correo no tiene un formato valido")
    private String correo;

    @NotBlank(message = "La respuesta es obligatoria")
    private String respuesta;

    @NotBlank(message = "La nueva clave es obligatoria")
    @Size(min = 6, max = 60, message = "La clave debe tener entre 6 y 60 caracteres")
    private String claveNueva;
}

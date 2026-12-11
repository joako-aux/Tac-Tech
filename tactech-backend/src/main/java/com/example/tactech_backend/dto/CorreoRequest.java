package com.example.tactech_backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Primer paso de la recuperacion de contraseña: solo el correo. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CorreoRequest {

    @NotBlank(message = "El correo es obligatorio")
    @Email(message = "El correo no tiene un formato valido")
    private String correo;
}

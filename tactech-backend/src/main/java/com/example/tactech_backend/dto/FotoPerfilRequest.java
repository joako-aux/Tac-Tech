package com.example.tactech_backend.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Foto de perfil en JPEG codificada en Base64 (la app la reduce y comprime antes de enviarla). */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class FotoPerfilRequest {

    @NotBlank(message = "El correo es obligatorio")
    private String correo;

    @NotBlank(message = "La foto es obligatoria")
    private String fotoBase64;
}

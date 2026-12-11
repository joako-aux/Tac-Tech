package com.example.tactech_backend.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Imagen JPEG codificada en Base64 (la app la reduce antes de enviarla). */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ImagenRequest {

    @NotBlank(message = "La imagen es obligatoria")
    private String imagenBase64;
}

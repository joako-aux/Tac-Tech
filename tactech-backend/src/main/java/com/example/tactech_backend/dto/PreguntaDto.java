package com.example.tactech_backend.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** Pregunta de seguridad de una cuenta (nunca la respuesta). */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PreguntaDto {
    private String pregunta;
}

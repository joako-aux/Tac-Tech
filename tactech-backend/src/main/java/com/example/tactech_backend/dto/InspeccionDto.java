package com.example.tactech_backend.dto;

import com.example.tactech_backend.entity.EstadoInspeccion;
import com.example.tactech_backend.entity.ResultadoInspeccion;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** Inspeccion que viaja entre la app y el backend. Mismas reglas que ValidadorInspeccion en la app. */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class InspeccionDto {

    @NotBlank(message = "El id es obligatorio")
    @Size(max = 36)
    private String id;

    @NotBlank(message = "El ticket es obligatorio")
    private String ticketId;

    private String guiaId;

    @NotBlank(message = "El inspector es obligatorio")
    @Email(message = "El correo del inspector no es valido")
    private String inspectorCorreo;

    /** Solo de salida: nombre del inspector para mostrarlo en el panel del administrador. */
    private String inspectorNombre;

    private String asignadaPor;

    @Size(max = 300, message = "El motivo admite hasta 300 caracteres")
    private String motivo;

    @NotNull(message = "El estado es obligatorio")
    private EstadoInspeccion estado;

    private ResultadoInspeccion resultado;

    @Size(max = 500, message = "El comentario admite hasta 500 caracteres")
    private String comentario;

    @Size(max = 500)
    private String fotoUri;

    private Double latitud;

    private Double longitud;

    private Double distanciaMetros;

    private LocalDateTime fechaAsignacion;

    private LocalDateTime fechaInspeccion;

    private LocalDateTime fechaActualizacion;
}

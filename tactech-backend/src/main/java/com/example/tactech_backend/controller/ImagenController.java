package com.example.tactech_backend.controller;

import com.example.tactech_backend.dto.ImagenRequest;
import com.example.tactech_backend.service.ImagenService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Imagenes de las evidencias. El id es el de la foto del reporte (FotoGuia) o el de la
 * inspeccion. Asi la foto se ve en cualquier telefono, no solo en el que la tomo.
 */
@RestController
@RequestMapping("/api/imagenes")
@RequiredArgsConstructor
public class ImagenController {

    private final ImagenService imagenService;

    @GetMapping(value = "/{id}", produces = MediaType.IMAGE_JPEG_VALUE)
    public byte[] obtener(@PathVariable String id) {
        return imagenService.obtener(id);
    }

    /** 204: guardada (o reemplazada si ya existia). */
    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void guardar(@PathVariable String id, @Valid @RequestBody ImagenRequest datos) {
        imagenService.guardar(id, datos.getImagenBase64());
    }
}

package com.example.tactech_backend.controller;

import com.example.tactech_backend.dto.InspeccionDto;
import com.example.tactech_backend.service.InspeccionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Inspecciones en terreno del Inspector de area. */
@RestController
@RequestMapping("/api/inspecciones")
@RequiredArgsConstructor
public class InspeccionController {

    private final InspeccionService inspeccionService;

    /** /api/inspecciones?inspector=correo o ?ticketId=id; sin filtros, todas (administrador). */
    @GetMapping
    public List<InspeccionDto> listar(
            @RequestParam(required = false) String inspector,
            @RequestParam(required = false) String ticketId
    ) {
        return inspeccionService.listar(inspector, ticketId);
    }

    @GetMapping("/{id}")
    public InspeccionDto obtener(@PathVariable String id) {
        return inspeccionService.obtener(id);
    }

    /** Upsert por id: lo usa la sincronizacion de la app (encargo del admin o resultado del inspector). */
    @PutMapping("/{id}")
    public InspeccionDto guardar(@PathVariable String id, @Valid @RequestBody InspeccionDto datos) {
        return inspeccionService.guardar(id, datos);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable String id) {
        inspeccionService.eliminar(id);
    }
}

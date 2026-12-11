package com.example.tactech_backend.service;

import com.example.tactech_backend.entity.ImagenEvidencia;
import com.example.tactech_backend.exception.RecursoNoEncontradoException;
import com.example.tactech_backend.exception.ReglaNegocioException;
import com.example.tactech_backend.repository.ImagenEvidenciaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Base64;

/** Guarda y entrega las imagenes de las evidencias (reportes e inspecciones). */
@Service
@RequiredArgsConstructor
public class ImagenService {

    /** Una foto de evidencia reducida en la app pesa ~200 KB; 3 MB deja margen. */
    static final int MAX_BYTES = 3 * 1024 * 1024;

    private final ImagenEvidenciaRepository repository;

    /** Crea o reemplaza (la app puede reenviarla si la sincronizacion se corto). */
    @Transactional
    public void guardar(String id, String imagenBase64) {
        if (id == null || id.isBlank() || id.length() > 36) {
            throw new ReglaNegocioException("El id de la imagen no es valido");
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(imagenBase64);
        } catch (IllegalArgumentException e) {
            throw new ReglaNegocioException("La imagen no tiene un formato valido");
        }
        if (bytes.length == 0) {
            throw new ReglaNegocioException("La imagen esta vacia");
        }
        if (bytes.length > MAX_BYTES) {
            throw new ReglaNegocioException("La imagen supera los 3 MB");
        }
        repository.save(new ImagenEvidencia(id, bytes, LocalDateTime.now()));
    }

    @Transactional(readOnly = true)
    public byte[] obtener(String id) {
        return repository.findById(id)
                .map(ImagenEvidencia::getImagen)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe la imagen " + id));
    }
}

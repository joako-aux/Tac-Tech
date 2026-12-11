package com.example.tactech_backend.service;

import com.example.tactech_backend.entity.ImagenEvidencia;
import com.example.tactech_backend.exception.RecursoNoEncontradoException;
import com.example.tactech_backend.exception.ReglaNegocioException;
import com.example.tactech_backend.repository.ImagenEvidenciaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Imagenes de evidencias guardadas en MySQL para verlas desde cualquier telefono. */
@ExtendWith(MockitoExtension.class)
class ImagenServiceTest {

    @Mock
    private ImagenEvidenciaRepository repository;

    @InjectMocks
    private ImagenService service;

    @Test
    void guardaYEntregaLaImagen() {
        byte[] jpeg = {1, 2, 3};
        service.guardar("foto-1", Base64.getEncoder().encodeToString(jpeg));

        ArgumentCaptor<ImagenEvidencia> captor = ArgumentCaptor.forClass(ImagenEvidencia.class);
        verify(repository).save(captor.capture());
        assertEquals("foto-1", captor.getValue().getId());
        assertArrayEquals(jpeg, captor.getValue().getImagen());

        when(repository.findById("foto-1")).thenReturn(Optional.of(new ImagenEvidencia("foto-1", jpeg, LocalDateTime.now())));
        assertArrayEquals(jpeg, service.obtener("foto-1"));
    }

    @Test
    void rechazaImagenesInvalidasVaciasOGrandes() {
        assertThrows(ReglaNegocioException.class, () -> service.guardar("foto-1", "no-es-base64!!"));
        assertThrows(ReglaNegocioException.class, () -> service.guardar("foto-1", ""));
        String grande = Base64.getEncoder().encodeToString(new byte[ImagenService.MAX_BYTES + 1]);
        assertThrows(ReglaNegocioException.class, () -> service.guardar("foto-1", grande));
        assertThrows(ReglaNegocioException.class, () -> service.guardar(" ", "AQID"));
        verify(repository, never()).save(any());
    }

    @Test
    void imagenInexistenteEs404() {
        when(repository.findById("nada")).thenReturn(Optional.empty());
        assertThrows(RecursoNoEncontradoException.class, () -> service.obtener("nada"));
    }
}

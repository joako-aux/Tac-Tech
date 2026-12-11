package com.example.tactech_backend.service;

import com.example.tactech_backend.dto.InspeccionDto;
import com.example.tactech_backend.entity.EstadoInspeccion;
import com.example.tactech_backend.entity.Guia;
import com.example.tactech_backend.entity.Inspeccion;
import com.example.tactech_backend.entity.Rol;
import com.example.tactech_backend.entity.Usuario;
import com.example.tactech_backend.exception.RecursoNoEncontradoException;
import com.example.tactech_backend.exception.ReglaNegocioException;
import com.example.tactech_backend.repository.GuiaRepository;
import com.example.tactech_backend.repository.InspeccionRepository;
import com.example.tactech_backend.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Inspecciones en terreno. Las encarga el administrador (ASIGNADA) o las crea el propio
 * inspector al elegir libremente un trabajo; al fiscalizar quedan REALIZADA con su
 * resultado, ubicacion, distancia al reporte del tecnico, comentario y foto.
 *
 * Regla para no duplicar trabajo: **una sola inspeccion por ticket**. Un ticket que ya tiene
 * una inspeccion (asignada o realizada, de cualquier inspector) no admite otra, ni un nuevo
 * encargo del administrador ni una inspeccion libre. Se puede inspeccionar en cualquier estado
 * del ticket, aunque el tecnico aun no emita reporte (entonces no hay distancia).
 * La distancia al punto del tecnico se recalcula aqui (Haversine) y no se confia en la del telefono.
 */
@Service
@RequiredArgsConstructor
public class InspeccionService {

    private final InspeccionRepository inspeccionRepository;
    private final TicketService ticketService;
    private final GuiaRepository guiaRepository;
    private final UsuarioRepository usuarioRepository;

    /**
     * @param inspector correo: inspecciones de ese inspector (opcional)
     * @param ticketId  inspecciones de un ticket (opcional)
     */
    @Transactional(readOnly = true)
    public List<InspeccionDto> listar(String inspector, String ticketId) {
        List<Inspeccion> lista;
        if (inspector != null && !inspector.isBlank()) {
            lista = inspeccionRepository.findByInspectorCorreoIgnoreCaseOrderByFechaActualizacionDesc(inspector.trim());
        } else if (ticketId != null && !ticketId.isBlank()) {
            lista = inspeccionRepository.findByTicket_IdOrderByFechaActualizacionDesc(ticketId);
        } else {
            lista = inspeccionRepository.findAllByOrderByFechaActualizacionDesc();
        }
        return lista.stream().map(this::aDto).toList();
    }

    @Transactional(readOnly = true)
    public InspeccionDto obtener(String id) {
        return aDto(buscar(id));
    }

    /**
     * Upsert por id (lo usa la sincronizacion de la app).
     * 409 si se intenta volver a ASIGNADA una inspeccion que ya se realizo: gana el servidor.
     */
    @Transactional
    public InspeccionDto guardar(String id, InspeccionDto datos) {
        Inspeccion inspeccion = inspeccionRepository.findById(id).orElse(null);
        if (inspeccion != null
                && inspeccion.getEstado() == EstadoInspeccion.REALIZADA
                && datos.getEstado() == EstadoInspeccion.ASIGNADA) {
            throw new ReglaNegocioException("La inspeccion ya fue realizada");
        }
        if (datos.getEstado() == EstadoInspeccion.REALIZADA
                && (datos.getResultado() == null || datos.getLatitud() == null || datos.getLongitud() == null)) {
            throw new ReglaNegocioException("Una inspeccion realizada necesita resultado y ubicacion del inspector");
        }
        if (inspeccion == null) {
            validarSinDuplicados(id, datos);
            inspeccion = new Inspeccion();
            inspeccion.setId(id);
        }

        LocalDateTime ahora = LocalDateTime.now();
        inspeccion.setTicket(ticketService.buscar(datos.getTicketId()));
        inspeccion.setGuia(datos.getGuiaId() == null || datos.getGuiaId().isBlank() ? null : buscarGuia(datos.getGuiaId()));
        Usuario inspector = buscarInspectorActivo(datos.getInspectorCorreo());
        inspeccion.setInspector(inspector);
        inspeccion.setInspectorCorreo(inspector.getCorreo());
        inspeccion.setAsignadaPor(datos.getAsignadaPor());
        inspeccion.setMotivo(datos.getMotivo());
        inspeccion.setEstado(datos.getEstado());
        inspeccion.setResultado(datos.getResultado());
        inspeccion.setComentario(datos.getComentario());
        inspeccion.setFotoUri(datos.getFotoUri());
        inspeccion.setLatitud(datos.getLatitud());
        inspeccion.setLongitud(datos.getLongitud());
        inspeccion.setDistanciaMetros(distanciaAlTecnico(inspeccion.getGuia(), datos));
        if (inspeccion.getFechaAsignacion() == null) {
            inspeccion.setFechaAsignacion(datos.getFechaAsignacion() != null ? datos.getFechaAsignacion() : ahora);
        }
        inspeccion.setFechaInspeccion(datos.getFechaInspeccion());
        inspeccion.setFechaActualizacion(datos.getFechaActualizacion() != null ? datos.getFechaActualizacion() : ahora);
        return aDto(inspeccionRepository.save(inspeccion));
    }

    /** Una sola inspeccion por ticket. Solo para inspecciones nuevas: la sincronizacion repite ids existentes. */
    private void validarSinDuplicados(String id, InspeccionDto datos) {
        if (inspeccionRepository.existsByTicket_IdAndIdNot(datos.getTicketId(), id)) {
            throw new ReglaNegocioException("Ese ticket ya tiene una inspeccion (asignada o realizada)");
        }
    }

    /**
     * Metros entre donde estaba el inspector y donde el tecnico registro su reporte.
     * Null si falta alguna de las dos ubicaciones.
     */
    static Double distanciaAlTecnico(Guia guia, InspeccionDto datos) {
        if (guia == null || guia.getLatitud() == null || guia.getLongitud() == null
                || datos.getLatitud() == null || datos.getLongitud() == null) {
            return null;
        }
        return metrosEntre(guia.getLatitud(), guia.getLongitud(), datos.getLatitud(), datos.getLongitud());
    }

    /** Formula de Haversine sobre una Tierra de radio 6.371 km (misma formula que la app). */
    static double metrosEntre(double lat1, double lon1, double lat2, double lon2) {
        final double radioTierra = 6_371_000.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return radioTierra * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    /** Solo se puede anular un encargo que el inspector aun no realiza. */
    @Transactional
    public void eliminar(String id) {
        Inspeccion inspeccion = buscar(id);
        if (inspeccion.getEstado() == EstadoInspeccion.REALIZADA) {
            throw new ReglaNegocioException("Una inspeccion realizada no se puede eliminar");
        }
        inspeccionRepository.delete(inspeccion);
    }

    private Inspeccion buscar(String id) {
        return inspeccionRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe la inspeccion " + id));
    }

    private Guia buscarGuia(String id) {
        return guiaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe la guia " + id));
    }

    private Usuario buscarInspectorActivo(String correo) {
        return usuarioRepository.findByCorreoIgnoreCase(correo.trim())
                .filter(u -> u.getRol() == Rol.INSPECTOR && u.isActivo())
                .orElseThrow(() -> new ReglaNegocioException("No existe un inspector activo con el correo " + correo));
    }

    private InspeccionDto aDto(Inspeccion i) {
        return new InspeccionDto(
                i.getId(),
                i.getTicket().getId(),
                i.getGuia() != null ? i.getGuia().getId() : null,
                i.getInspectorCorreo(),
                i.getInspector().getNombre(),
                i.getAsignadaPor(),
                i.getMotivo(),
                i.getEstado(),
                i.getResultado(),
                i.getComentario(),
                i.getFotoUri(),
                i.getLatitud(),
                i.getLongitud(),
                i.getDistanciaMetros(),
                i.getFechaAsignacion(),
                i.getFechaInspeccion(),
                i.getFechaActualizacion()
        );
    }
}

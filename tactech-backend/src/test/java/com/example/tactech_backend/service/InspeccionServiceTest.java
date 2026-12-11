package com.example.tactech_backend.service;

import com.example.tactech_backend.dto.InspeccionDto;
import com.example.tactech_backend.entity.EstadoInspeccion;
import com.example.tactech_backend.entity.Guia;
import com.example.tactech_backend.entity.Inspeccion;
import com.example.tactech_backend.entity.ResultadoInspeccion;
import com.example.tactech_backend.entity.Rol;
import com.example.tactech_backend.entity.Ticket;
import com.example.tactech_backend.entity.Usuario;
import com.example.tactech_backend.exception.ReglaNegocioException;
import com.example.tactech_backend.repository.GuiaRepository;
import com.example.tactech_backend.repository.InspeccionRepository;
import com.example.tactech_backend.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/** Reglas de las inspecciones: sin duplicados y distancia calculada en el servidor (Haversine). */
@ExtendWith(MockitoExtension.class)
class InspeccionServiceTest {

    @Mock
    private InspeccionRepository inspeccionRepository;
    @Mock
    private TicketService ticketService;
    @Mock
    private GuiaRepository guiaRepository;
    @Mock
    private UsuarioRepository usuarioRepository;

    @InjectMocks
    private InspeccionService inspeccionService;

    private static final String INSPECTOR = "inspector@tactech.cl";

    private InspeccionDto dto(String asignadaPor, EstadoInspeccion estado, String guiaId) {
        InspeccionDto d = new InspeccionDto();
        d.setId("i-1");
        d.setTicketId("t-1");
        d.setGuiaId(guiaId);
        d.setInspectorCorreo(INSPECTOR);
        d.setAsignadaPor(asignadaPor);
        d.setEstado(estado);
        if (estado == EstadoInspeccion.REALIZADA) {
            d.setResultado(ResultadoInspeccion.CONFORME);
            d.setLatitud(-33.4182);
            d.setLongitud(-70.6044);
            d.setDistanciaMetros(999_999.0); // valor del telefono: el servidor no lo usa
        }
        return d;
    }

    private void inspectorActivo() {
        Usuario inspector = Usuario.builder().id(5L).nombre("Inspector Demo").correo(INSPECTOR)
                .clave("x").rol(Rol.INSPECTOR).activo(true).build();
        when(usuarioRepository.findByCorreoIgnoreCase(INSPECTOR)).thenReturn(Optional.of(inspector));
        when(ticketService.buscar("t-1")).thenReturn(Ticket.builder().id("t-1").build());
        when(inspeccionRepository.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void haversineCalculaLosMetros() {
        // Una milesima de grado de latitud son ~111 m
        assertEquals(111.2, InspeccionService.metrosEntre(-33.4172, -70.6044, -33.4182, -70.6044), 1.0);
        assertEquals(0.0, InspeccionService.metrosEntre(-33.4, -70.6, -33.4, -70.6), 0.001);
    }

    @Test
    void laDistanciaLaCalculaElServidorContraLaGuiaDelTecnico() {
        inspectorActivo();
        when(inspeccionRepository.findById("i-1")).thenReturn(Optional.empty());
        Guia guia = Guia.builder().id("g-1").latitud(-33.4172).longitud(-70.6044).build();
        when(guiaRepository.findById("g-1")).thenReturn(Optional.of(guia));

        InspeccionDto guardada = inspeccionService.guardar("i-1", dto(null, EstadoInspeccion.REALIZADA, "g-1"));

        assertEquals(111.2, guardada.getDistanciaMetros(), 1.0);
    }

    @Test
    void sinCoordenadasDelTecnicoNoHayDistancia() {
        assertNull(InspeccionService.distanciaAlTecnico(null, dto(null, EstadoInspeccion.REALIZADA, null)));
        Guia sinGps = Guia.builder().id("g-2").build();
        assertNull(InspeccionService.distanciaAlTecnico(sinGps, dto(null, EstadoInspeccion.REALIZADA, "g-2")));
    }

    @Test
    void unTicketConInspeccionNoAdmiteOtraNiComoEncargo() {
        when(inspeccionRepository.findById("i-1")).thenReturn(Optional.empty());
        when(inspeccionRepository.existsByTicket_IdAndIdNot("t-1", "i-1")).thenReturn(true);

        ReglaNegocioException e = assertThrows(ReglaNegocioException.class,
                () -> inspeccionService.guardar("i-1", dto("admin@tactech.cl", EstadoInspeccion.ASIGNADA, null)));
        assertEquals("Ese ticket ya tiene una inspeccion (asignada o realizada)", e.getMessage());
    }

    @Test
    void unTicketConInspeccionNoAdmiteUnaInspeccionLibre() {
        when(inspeccionRepository.findById("i-1")).thenReturn(Optional.empty());
        when(inspeccionRepository.existsByTicket_IdAndIdNot("t-1", "i-1")).thenReturn(true);

        assertThrows(ReglaNegocioException.class,
                () -> inspeccionService.guardar("i-1", dto(null, EstadoInspeccion.REALIZADA, "g-1")));
    }

    @Test
    void sinReporteDelTecnicoSeGuardaSinDistancia() {
        inspectorActivo();
        when(inspeccionRepository.findById("i-1")).thenReturn(Optional.empty());

        InspeccionDto guardada = inspeccionService.guardar("i-1", dto(null, EstadoInspeccion.REALIZADA, null));

        assertNull(guardada.getDistanciaMetros());
    }

    @Test
    void laSincronizacionDeUnaInspeccionExistenteNoSeBloquea() {
        inspectorActivo();
        Inspeccion existente = new Inspeccion();
        existente.setId("i-1");
        existente.setEstado(EstadoInspeccion.ASIGNADA);
        when(inspeccionRepository.findById("i-1")).thenReturn(Optional.of(existente));

        InspeccionDto guardada = inspeccionService.guardar("i-1", dto("admin@tactech.cl", EstadoInspeccion.REALIZADA, null));

        assertEquals(EstadoInspeccion.REALIZADA, guardada.getEstado());
    }
}

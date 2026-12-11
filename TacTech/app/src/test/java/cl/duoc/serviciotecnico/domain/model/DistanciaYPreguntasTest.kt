package cl.duoc.serviciotecnico.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Capa DOMAIN: distancia GPS (Haversine), preguntas de seguridad y el 4to rol. */
class DistanciaYPreguntasTest {

    @Test
    fun mismoPuntoEstaACeroMetros() {
        assertEquals(0.0, Distancia.metrosEntre(-33.4172, -70.6044, -33.4172, -70.6044), 0.001)
    }

    @Test
    fun unaCuadraEnLasCondesSonPocosMetros() {
        // ~111 m por cada milesima de grado de latitud
        val metros = Distancia.metrosEntre(-33.4172, -70.6044, -33.4182, -70.6044)
        assertEquals(111.2, metros, 1.0)
    }

    @Test
    fun santiagoAValparaisoSonUnos100Km() {
        val metros = Distancia.metrosEntre(-33.4489, -70.6693, -33.0472, -71.6127)
        assertTrue(metros in 95_000.0..105_000.0)
    }

    @Test
    fun textoEnMetrosYEnKilometros() {
        assertEquals("35 m", Distancia.texto(35.4))
        assertEquals("999 m", Distancia.texto(999.0))
        assertEquals("1,2 km", Distancia.texto(1_234.0))
        assertEquals("98,6 km", Distancia.texto(98_600.0))
    }

    @Test
    fun hayCincoPreguntasDeSeguridadSinRepetir() {
        assertEquals(5, PreguntasSeguridad.opciones.size)
        assertEquals(5, PreguntasSeguridad.opciones.distinct().size)
        assertTrue(PreguntasSeguridad.opciones.all { it.startsWith("¿") && it.endsWith("?") })
    }

    @Test
    fun elInspectorEsElCuartoRol() {
        assertEquals(4, Rol.entries.size)
        assertEquals("Inspector", Rol.INSPECTOR.etiqueta)
        val inspector = Usuario("inspector@tactech.cl", "Inspector Demo", Rol.INSPECTOR)
        assertTrue(inspector.esInspector)
        assertFalse(Usuario("tecnico@tactech.cl", "Tecnico", Rol.TECNICO).esInspector)
    }

    @Test
    fun estadosYResultadosDeInspeccionTienenEtiqueta() {
        assertEquals("Asignada", EstadoInspeccion.ASIGNADA.etiqueta)
        assertEquals("Realizada", EstadoInspeccion.REALIZADA.etiqueta)
        assertEquals("Conforme", ResultadoInspeccion.CONFORME.etiqueta)
        assertEquals("No conforme", ResultadoInspeccion.NO_CONFORME.etiqueta)
    }

    @Test
    fun hasta50MetrosLaUbicacionCoincide() {
        assertTrue(Distancia.coincide(0.0))
        assertTrue(Distancia.coincide(Distancia.COINCIDE_METROS))
        assertFalse(Distancia.coincide(50.1))
        assertEquals("Ubicacion coincide con la del tecnico (12 m)", Distancia.proximidad(12.0))
        assertEquals("A 230 m del punto donde el tecnico tomo su foto", Distancia.proximidad(230.0))
        assertEquals("A 1,2 km del punto donde el tecnico tomo su foto", Distancia.proximidad(1_234.0))
    }
}

package cl.duoc.serviciotecnico.data.local.dao

import cl.duoc.serviciotecnico.data.local.AppDatabase
import cl.duoc.serviciotecnico.domain.model.EstadoInspeccion
import cl.duoc.serviciotecnico.domain.model.ResultadoInspeccion
import cl.duoc.serviciotecnico.testutil.BaseEnMemoria
import cl.duoc.serviciotecnico.testutil.FECHA_BASE
import cl.duoc.serviciotecnico.testutil.INSPECTOR
import cl.duoc.serviciotecnico.testutil.equipo
import cl.duoc.serviciotecnico.testutil.guia
import cl.duoc.serviciotecnico.testutil.inspeccion
import cl.duoc.serviciotecnico.testutil.ticket
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Capa DATA (Room): inspecciones del Inspector de area y las consultas nuevas de reportes. */
@RunWith(RobolectricTestRunner::class)
class InspeccionDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: InspeccionDao

    @Before
    fun abrir() {
        db = BaseEnMemoria.crear()
        dao = db.inspeccionDao()
    }

    @After
    fun cerrar() = db.close()

    @Test
    fun consultasPorInspectorTicketEId() = runBlocking<Unit> {
        dao.insertar(inspeccion(id = "i-1"))
        dao.insertar(inspeccion(id = "i-2", ticketId = "t-2", resultado = ResultadoInspeccion.CONFORME, fecha = FECHA_BASE.plusDays(1)))
        dao.insertar(inspeccion(id = "i-3", inspectorCorreo = "otro@tactech.cl", fecha = FECHA_BASE.plusDays(2)))

        assertEquals(listOf("i-3", "i-2", "i-1"), dao.observarTodas().first().map { it.id })
        assertEquals(listOf("i-2", "i-1"), dao.observarDeInspector(INSPECTOR.correo).first().map { it.id })
        assertEquals(listOf("i-2"), dao.observarPorTicket("t-2").first().map { it.id })
        assertEquals(ResultadoInspeccion.CONFORME, dao.observarPorId("i-2").first()?.resultado)
        assertEquals(EstadoInspeccion.ASIGNADA, dao.obtenerPorId("i-1")?.estado)
        assertNull(dao.obtenerPorId("no-existe")?.resultado)

        dao.actualizar(inspeccion(id = "i-1", resultado = ResultadoInspeccion.NO_CONFORME))
        assertTrue(dao.obtenerPorId("i-1")!!.realizada)
    }

    @Test
    fun sincronizacionDeInspecciones() = runBlocking<Unit> {
        dao.insertar(inspeccion(pendienteSync = true))
        assertEquals(1, dao.contarPendientes().first())
        assertEquals(listOf("i-1"), dao.idsPendientes())
        assertEquals(1, dao.pendientes().size)

        // Si cambio mientras viajaba al servidor, sigue pendiente
        dao.marcarSincronizado("i-1", FECHA_BASE.plusMinutes(1))
        assertTrue(dao.obtenerPorId("i-1")!!.pendienteSync)

        dao.marcarSincronizado("i-1", FECHA_BASE)
        assertFalse(dao.obtenerPorId("i-1")!!.pendienteSync)

        dao.upsertTodas(listOf(inspeccion(id = "i-1", resultado = ResultadoInspeccion.CONFORME), inspeccion(id = "i-9")))
        assertEquals(2, dao.observarTodas().first().size)
        assertEquals(0, dao.contarPendientes().first())
    }

    @Test
    fun reportesParaElInspector() = runBlocking<Unit> {
        db.equipoDao().insertar(equipo())
        db.ticketDao().insertar(ticket())
        val guias = db.guiaDao()
        guias.insertar(guia(id = "g-1", numero = 1))
        guias.insertar(guia(id = "g-2", numero = 2))
        guias.insertar(guia(id = "g-3", numero = 3, latitud = null, longitud = null))

        assertEquals(3, guias.observarTodas().first().size)
        assertEquals("g-2", guias.obtenerPorId("g-2")?.id)
        assertNull(guias.obtenerPorId("no-existe"))
        // La ultima CON coordenadas (la g-3 no tiene GPS)
        assertEquals("g-2", guias.ultimaConUbicacion("t-1")?.id)
        assertNull(guias.ultimaConUbicacion("t-sin-reportes"))
    }
}

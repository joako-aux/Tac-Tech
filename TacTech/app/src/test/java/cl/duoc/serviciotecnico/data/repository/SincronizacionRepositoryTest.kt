package cl.duoc.serviciotecnico.data.repository

import cl.duoc.serviciotecnico.data.local.entity.FotoGuia
import cl.duoc.serviciotecnico.data.remote.dto.aDto
import cl.duoc.serviciotecnico.data.remote.dto.FotoGuiaDto
import cl.duoc.serviciotecnico.domain.model.EstadoInspeccion
import cl.duoc.serviciotecnico.domain.model.EstadoSolicitud
import cl.duoc.serviciotecnico.domain.model.EstadoTicket
import cl.duoc.serviciotecnico.domain.model.ResultadoInspeccion
import cl.duoc.serviciotecnico.domain.model.Rol
import cl.duoc.serviciotecnico.testutil.ApiServiceFalsa
import cl.duoc.serviciotecnico.testutil.DataStoreEnMemoria
import cl.duoc.serviciotecnico.testutil.EquipoDaoEnMemoria
import cl.duoc.serviciotecnico.testutil.FotoGuiaDaoEnMemoria
import cl.duoc.serviciotecnico.testutil.GuiaDaoEnMemoria
import cl.duoc.serviciotecnico.testutil.InspeccionDaoEnMemoria
import cl.duoc.serviciotecnico.testutil.RedFalsa
import cl.duoc.serviciotecnico.testutil.SolicitudDaoEnMemoria
import cl.duoc.serviciotecnico.testutil.TicketDaoEnMemoria
import cl.duoc.serviciotecnico.testutil.equipo
import cl.duoc.serviciotecnico.testutil.errorHttp
import cl.duoc.serviciotecnico.testutil.guia
import cl.duoc.serviciotecnico.testutil.inspeccion
import cl.duoc.serviciotecnico.testutil.solicitud
import cl.duoc.serviciotecnico.testutil.ticket
import cl.duoc.serviciotecnico.testutil.usuarioDto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * Capa REPOSITORY: sincronizacion offline-first, el punto mas critico de la app.
 *
 * Se prueba con DAO en memoria (Room), un microservicio falso (Retrofit) y una red falsa
 * (ConnectivityManager). Reglas verificadas:
 * - sube lo pendiente en orden y lo marca como enviado;
 * - ante un 409 gana el servidor; ante otro error, el cambio sigue pendiente;
 * - descarga solo lo que corresponde a cada rol, sin pisar cambios locales sin enviar;
 * - no sincroniza sin sesion ni dos veces al mismo tiempo.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SincronizacionRepositoryTest {

    private val tickets = TicketDaoEnMemoria()
    private val equipos = EquipoDaoEnMemoria()
    private val guias = GuiaDaoEnMemoria()
    private val fotos = FotoGuiaDaoEnMemoria()
    private val solicitudes = SolicitudDaoEnMemoria()
    private val inspecciones = InspeccionDaoEnMemoria()
    private val api = ApiServiceFalsa()
    private val red = RedFalsa(conectado = true)
    private val sesion = SesionRepository(DataStoreEnMemoria(), api)

    private fun crear(
        scope: CoroutineScope,
        enTransaccion: suspend (suspend () -> Unit) -> Unit = { it() }
    ) = SincronizacionRepository(tickets, equipos, guias, fotos, solicitudes, inspecciones, api, red, sesion, scope, enTransaccion)

    /** Inicia sesion contra el servidor falso y limpia el registro de llamadas. */
    private suspend fun iniciarComo(rol: Rol, correo: String) {
        api.usuarioLogin = usuarioDto(correo = correo, rol = rol)
        sesion.iniciarSesion(correo, "clave123")
        api.llamadas.clear()
    }

    @Test
    fun lasFotosDeReportesEInspeccionesSeSubenAlServidor() = runTest {
        iniciarComo(Rol.TECNICO, "tecnico@tactech.cl")
        guias.guardar(guia(pendienteSync = true))
        fotos.guardarTodas(listOf(
            FotoGuia(id = "f-1", guiaId = "g-1", uri = "content://foto/1"),
            FotoGuia(id = "f-2", guiaId = "g-1", uri = "content://foto/borrada")
        ))
        inspecciones.guardar(inspeccion(resultado = ResultadoInspeccion.CONFORME, pendienteSync = true))
        // La foto "borrada" ya no esta en el telefono: se omite sin frenar la sincronizacion
        val lector: LectorDeImagenes = { uri -> if (uri.endsWith("borrada")) null else byteArrayOf(1, 2, 3) }
        val repo = SincronizacionRepository(
            tickets, equipos, guias, fotos, solicitudes, inspecciones, api, red, sesion, backgroundScope,
            lectorDeImagenes = lector
        )

        assertTrue(repo.sincronizar())

        assertEquals(setOf("f-1", "i-1"), api.imagenes.keys)
        assertEquals("AQID", api.imagenes["f-1"])
        // La guia sube antes que sus imagenes
        assertTrue(api.llamadas.indexOf("guardarGuia(g-1)") < api.llamadas.indexOf("imagen(f-1)"))
        assertFalse(guias.buscar("g-1")!!.pendienteSync)
    }

    @Test
    fun siElServidorRechazaLaImagenLaGuiaSigueSinEnviar() = runTest {
        iniciarComo(Rol.TECNICO, "tecnico@tactech.cl")
        guias.guardar(guia(pendienteSync = true))
        fotos.guardarTodas(listOf(FotoGuia(id = "f-1", guiaId = "g-1", uri = "content://foto/1")))
        api.conflictosImagen = setOf("f-1")
        val repo = SincronizacionRepository(
            tickets, equipos, guias, fotos, solicitudes, inspecciones, api, red, sesion, backgroundScope,
            lectorDeImagenes = { byteArrayOf(1) }
        )

        // 409 en la imagen: gana el servidor y la guia queda enviada (no se reintenta para siempre)
        assertTrue(repo.sincronizar())
        assertFalse(guias.buscar("g-1")!!.pendienteSync)

        // Otro error (500): la guia queda pendiente para reintentar
        guias.guardar(guia(pendienteSync = true))
        api.conflictosImagen = emptySet()
        api.errorImagen = 500
        assertFalse(repo.sincronizar())
        assertTrue(guias.buscar("g-1")!!.pendienteSync)
    }

    @Test
    fun sinSesionNoSincroniza() = runTest {
        val repo = crear(backgroundScope)
        assertFalse(repo.sincronizar())
        assertTrue(api.llamadas.isEmpty())
    }

    @Test
    fun subeLoPendienteEnOrdenYLoMarcaEnviado() = runTest {
        iniciarComo(Rol.TECNICO, "tecnico@tactech.cl")
        solicitudes.guardar(solicitud(pendienteSync = true))
        equipos.guardar(equipo(pendienteSync = true))
        tickets.guardar(ticket(pendienteSync = true))
        guias.guardar(guia(pendienteSync = true))
        val repo = crear(backgroundScope)

        assertTrue(repo.sincronizar())

        val subidas = api.llamadas.filter { it.startsWith("guardar") }
        assertEquals(listOf("guardarSolicitud(s-1)", "guardarEquipo(eq-1)", "guardarTicket(t-1)", "guardarGuia(g-1)"), subidas)
        assertFalse(solicitudes.buscar("s-1")!!.pendienteSync)
        assertFalse(equipos.buscar("eq-1")!!.pendienteSync)
        assertFalse(tickets.buscar("t-1")!!.pendienteSync)
        assertFalse(guias.buscar("g-1")!!.pendienteSync)
    }

    @Test
    fun conflicto409GanaElServidor() = runTest {
        iniciarComo(Rol.CLIENTE, "cliente@tactech.cl")
        // El cliente cancelo offline, pero el administrador ya la habia confirmado en el servidor
        solicitudes.guardar(solicitud(estado = EstadoSolicitud.CANCELADA, pendienteSync = true))
        api.solicitudes += solicitud(estado = EstadoSolicitud.CONFIRMADA, ticketId = "t-1").aDto()
        api.conflictos = setOf("s-1")
        val repo = crear(backgroundScope)

        assertTrue(repo.sincronizar())

        val local = solicitudes.buscar("s-1")!!
        assertEquals(EstadoSolicitud.CONFIRMADA, local.estado)
        assertFalse(local.pendienteSync)
    }

    @Test
    fun errorDelServidorDejaElCambioPendiente() = runTest {
        iniciarComo(Rol.TECNICO, "tecnico@tactech.cl")
        tickets.guardar(ticket(pendienteSync = true))
        val repo = crear(backgroundScope)
        api.fallaRed = errorHttp(500)

        assertFalse(repo.sincronizar())
        runCurrent()

        assertTrue(tickets.buscar("t-1")!!.pendienteSync)
        assertEquals("El servidor respondio 500", repo.estado.value.error)
    }

    @Test
    fun sinConexionConElServidorEsErrorDeRed() = runTest {
        iniciarComo(Rol.TECNICO, "tecnico@tactech.cl")
        val repo = crear(backgroundScope)
        api.fallaRed = IOException("timeout")

        assertFalse(repo.sincronizar())
        runCurrent()

        assertEquals("Sin conexion con el servidor", repo.estado.value.error)
    }

    @Test
    fun datoInvalidoDelServidorNoRompeLaApp() = runTest {
        iniciarComo(Rol.TECNICO, "tecnico@tactech.cl")
        // Un enum desconocido (ej: version nueva del backend) hace fallar el mapeo
        api.tickets += ticket().aDto().copy(prioridad = "URGENTE")
        val repo = crear(backgroundScope)

        assertFalse(repo.sincronizar())
        runCurrent()

        assertEquals("No se pudo sincronizar", repo.estado.value.error)
    }

    @Test
    fun elTecnicoDescargaSusTicketsYGuias() = runTest {
        iniciarComo(Rol.TECNICO, "tecnico@tactech.cl")
        api.tickets += ticket(id = "t-1", tecnicoCorreo = "tecnico@tactech.cl").aDto()
        api.tickets += ticket(id = "t-2", tecnicoCorreo = "otro@tactech.cl").aDto()
        api.equipos += equipo().aDto()
        api.guias += guia().aDto(emptyList()).copy(fotos = listOf(FotoGuiaDto("f-1", "content://f1", "2025-11-02T10:30")))
        val repo = crear(backgroundScope)

        assertTrue(repo.sincronizar())

        assertTrue("tickets(tecnico=tecnico@tactech.cl,cliente=null)" in api.llamadas)
        assertTrue("guias(tecnico=tecnico@tactech.cl)" in api.llamadas)
        assertTrue(api.llamadas.none { it.startsWith("solicitudes") })
        assertEquals(listOf("t-1"), tickets.todas.map { it.id })
        assertNotNull(equipos.buscar("eq-1"))
        assertEquals(1, fotos.todas.size)
    }

    @Test
    fun elClienteDescargaSusSolicitudesYTicketsSinGuias() = runTest {
        iniciarComo(Rol.CLIENTE, "cliente@tactech.cl")
        api.solicitudes += solicitud(id = "s-1", ticketId = "t-1").aDto()
        api.solicitudes += solicitud(id = "s-2", clienteCorreo = "otro@cliente.cl").aDto()
        api.tickets += ticket(id = "t-1", solicitudId = "s-1").aDto()
        val repo = crear(backgroundScope)

        assertTrue(repo.sincronizar())

        assertTrue("solicitudes(cliente=cliente@tactech.cl)" in api.llamadas)
        assertTrue("tickets(tecnico=null,cliente=cliente@tactech.cl)" in api.llamadas)
        assertTrue(api.llamadas.none { it.startsWith("guias") })
        assertEquals(listOf("s-1"), solicitudes.todas.map { it.id })
        assertEquals(listOf("t-1"), tickets.todas.map { it.id })
    }

    @Test
    fun elAdministradorDescargaTodo() = runTest {
        iniciarComo(Rol.ADMINISTRADOR, "admin@tactech.cl")
        api.solicitudes += solicitud(id = "s-1").aDto()
        api.solicitudes += solicitud(id = "s-2", clienteCorreo = "otro@cliente.cl").aDto()
        api.guias += guia().aDto(emptyList())
        val repo = crear(backgroundScope)

        assertTrue(repo.sincronizar())

        assertTrue("solicitudes(cliente=null)" in api.llamadas)
        assertTrue("guias(tecnico=null)" in api.llamadas)
        assertEquals(2, solicitudes.todas.size)
        assertEquals(1, guias.todas.size)
    }

    @Test
    fun laDescargaNoPisaCambiosLocalesSinEnviar() = runTest {
        iniciarComo(Rol.TECNICO, "tecnico@tactech.cl")
        tickets.guardar(ticket(estado = EstadoTicket.TRANSITO, pendienteSync = true))
        api.tickets += ticket(estado = EstadoTicket.ABIERTO).aDto()
        val repo = crear(backgroundScope, enTransaccion = { bloque ->
            // Justo antes de guardar lo descargado, el tecnico vuelve a modificar el ticket
            tickets.guardar(ticket(estado = EstadoTicket.TRABAJO_EN_PROCESO, pendienteSync = true))
            bloque()
        })

        assertTrue(repo.sincronizar())

        val local = tickets.buscar("t-1")!!
        assertEquals(EstadoTicket.TRABAJO_EN_PROCESO, local.estado)
        assertTrue(local.pendienteSync)
    }

    @Test
    fun noSincronizaDosVecesAlMismoTiempo() = runTest {
        iniciarComo(Rol.TECNICO, "tecnico@tactech.cl")
        var segunda: Boolean? = null
        lateinit var repo: SincronizacionRepository
        repo = crear(backgroundScope, enTransaccion = { bloque ->
            segunda = repo.sincronizar() // ocurre mientras la primera tiene el candado
            bloque()
        })

        assertTrue(repo.sincronizar())
        assertEquals(false, segunda)
    }

    @Test
    fun elEstadoInformaRedPendientesYUltimaSincronizacion() = runTest {
        iniciarComo(Rol.TECNICO, "tecnico@tactech.cl")
        tickets.guardar(ticket(pendienteSync = true))
        guias.guardar(guia(pendienteSync = true))
        val repo = crear(backgroundScope)
        runCurrent()

        assertTrue(repo.estado.value.enLinea)
        assertEquals(2, repo.estado.value.pendientes)
        assertNull(repo.estado.value.ultimaSync)

        repo.sincronizar()
        runCurrent()

        assertEquals(0, repo.estado.value.pendientes)
        assertNotNull(repo.estado.value.ultimaSync)
        assertNull(repo.estado.value.error)
        assertFalse(repo.estado.value.sincronizando)
    }

    @Test
    fun alVolverLaConexionSincronizaSolo() = runTest {
        iniciarComo(Rol.TECNICO, "tecnico@tactech.cl")
        red.enLinea.value = false
        tickets.guardar(ticket(pendienteSync = true))
        val repo = crear(backgroundScope)

        repo.iniciar()
        esperarDebounce()
        assertTrue("Sin internet no debe intentar subir", api.llamadas.isEmpty())

        red.enLinea.value = true
        esperarDebounce()

        assertTrue("guardarTicket(t-1)" in api.llamadas)
        assertFalse(tickets.buscar("t-1")!!.pendienteSync)
    }

    /** iniciar() agrupa los cambios con debounce(1 s): se avanza el reloj virtual del test. */
    private fun TestScope.esperarDebounce() {
        advanceTimeBy(1_100)
        runCurrent()
    }

    // ---------- Inspector de area ----------

    @Test
    fun laInspeccionSeSubeDespuesDeLasGuias() = runTest {
        iniciarComo(Rol.INSPECTOR, "inspector@tactech.cl")
        guias.guardar(guia(pendienteSync = true))
        inspecciones.guardar(inspeccion(resultado = ResultadoInspeccion.CONFORME, pendienteSync = true))
        val repo = crear(backgroundScope)

        assertTrue(repo.sincronizar())

        val subidas = api.llamadas.filter { it.startsWith("guardar") }
        assertEquals(listOf("guardarGuia(g-1)", "guardarInspeccion(i-1)"), subidas)
        assertFalse(inspecciones.buscar("i-1")!!.pendienteSync)
    }

    @Test
    fun elInspectorDescargaTodosLosTicketsYSusInspecciones() = runTest {
        iniciarComo(Rol.INSPECTOR, "inspector@tactech.cl")
        api.tickets += ticket(id = "t-1", tecnicoCorreo = "tecnico@tactech.cl").aDto()
        api.tickets += ticket(id = "t-2", tecnicoCorreo = "otro@tactech.cl").aDto()
        api.guias += guia().aDto(emptyList())
        api.inspecciones += inspeccion(id = "i-1").aDto()
        api.inspecciones += inspeccion(id = "i-2", inspectorCorreo = "otro@tactech.cl").aDto()
        val repo = crear(backgroundScope)

        assertTrue(repo.sincronizar())

        assertTrue("tickets(tecnico=null,cliente=null)" in api.llamadas)
        // Todas las inspecciones (tambien las de otros inspectores): una sola inspeccion por ticket
        assertTrue("inspecciones(inspector=null)" in api.llamadas)
        assertTrue(api.llamadas.none { it.startsWith("solicitudes") })
        assertEquals(2, tickets.todas.size)
        assertEquals(1, guias.todas.size)
        assertEquals(listOf("i-1", "i-2"), inspecciones.todas.map { it.id }.sorted())
    }

    @Test
    fun elAdministradorDescargaTodasLasInspecciones() = runTest {
        iniciarComo(Rol.ADMINISTRADOR, "admin@tactech.cl")
        api.inspecciones += inspeccion(id = "i-1").aDto()
        api.inspecciones += inspeccion(id = "i-2", resultado = ResultadoInspeccion.NO_CONFORME).aDto()
        val repo = crear(backgroundScope)

        assertTrue(repo.sincronizar())

        assertTrue("inspecciones(inspector=null)" in api.llamadas)
        assertEquals(2, inspecciones.todas.size)
        assertEquals(ResultadoInspeccion.NO_CONFORME, inspecciones.buscar("i-2")!!.resultado)
    }

    @Test
    fun laDescargaNoPisaUnaInspeccionPendiente() = runTest {
        iniciarComo(Rol.INSPECTOR, "inspector@tactech.cl")
        // El inspector la realizo offline; el servidor aun la tiene como ASIGNADA
        inspecciones.guardar(inspeccion(resultado = ResultadoInspeccion.CONFORME, pendienteSync = true))
        api.inspecciones += inspeccion().aDto()
        api.fallaRed = null
        val repo = crear(backgroundScope)
        api.conflictos = setOf("i-1")

        assertTrue(repo.sincronizar())

        // 409: gana el servidor (asi lo decide el backend si ya estaba realizada)
        assertEquals(EstadoInspeccion.ASIGNADA, inspecciones.buscar("i-1")!!.estado)
    }

    @Test
    fun elClienteYElTecnicoNoDescarganInspecciones() = runTest {
        iniciarComo(Rol.TECNICO, "tecnico@tactech.cl")
        val repo = crear(backgroundScope)

        assertTrue(repo.sincronizar())

        assertTrue(api.llamadas.none { it.startsWith("inspecciones") })
    }

    @Test
    fun cuentaLasInspeccionesPendientes() = runTest {
        iniciarComo(Rol.INSPECTOR, "inspector@tactech.cl")
        inspecciones.guardar(inspeccion(pendienteSync = true))
        val repo = crear(backgroundScope)
        runCurrent()

        assertEquals(1, repo.estado.value.pendientes)
    }
}

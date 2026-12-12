package cl.duoc.serviciotecnico.ui.viewmodel

import cl.duoc.serviciotecnico.domain.model.Distancia
import cl.duoc.serviciotecnico.domain.model.EstadoInspeccion
import cl.duoc.serviciotecnico.domain.model.EstadoTicket
import cl.duoc.serviciotecnico.domain.model.ResultadoInspeccion
import cl.duoc.serviciotecnico.domain.model.Rol
import cl.duoc.serviciotecnico.domain.validation.CampoAsignacion
import cl.duoc.serviciotecnico.domain.validation.CampoInspeccion
import cl.duoc.serviciotecnico.testutil.ADMIN
import cl.duoc.serviciotecnico.testutil.EntornoDePrueba
import cl.duoc.serviciotecnico.testutil.INSPECTOR
import cl.duoc.serviciotecnico.testutil.MainDispatcherRule
import cl.duoc.serviciotecnico.testutil.guia
import cl.duoc.serviciotecnico.testutil.inspeccion
import cl.duoc.serviciotecnico.testutil.observar
import cl.duoc.serviciotecnico.testutil.ticket
import cl.duoc.serviciotecnico.testutil.usuarioDto
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

/** Capa VIEWMODEL: panel del inspector, inspeccion en terreno, encargos y revision del administrador. */
class InspeccionViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    // ---------- Panel del inspector ----------

    @Test
    fun elPanelSeparaEncargosReportesYRealizadas() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.iniciarComo(INSPECTOR)
        e.tickets.guardar(ticket())
        e.guias.guardar(guia())
        e.inspecciones.guardar(inspeccion(id = "i-1"))
        e.inspecciones.guardar(inspeccion(id = "i-2", resultado = ResultadoInspeccion.NO_CONFORME))
        e.inspecciones.guardar(inspeccion(id = "i-3", resultado = ResultadoInspeccion.CONFORME))
        e.inspecciones.guardar(inspeccion(id = "i-4", inspectorCorreo = "otro@tactech.cl"))
        val vm = InspectorViewModel(e.guiaRepository, e.ticketRepository, e.inspeccionRepository, e.sesion, e.sincronizacion)
        observar(vm.estado)

        val s = vm.estado.value
        assertFalse(s.cargando)
        assertEquals(INSPECTOR.correo, s.usuario?.correo)
        assertEquals(listOf("i-1"), s.encargos.map { it.inspeccion.id })
        assertEquals("Clinica Las Condes", s.encargos.single().ticket?.cliente)
        // t-1 no aparece en "Tickets": ya tiene inspecciones (una sola por ticket)
        assertEquals(0, s.cantidad(PestanaInspector.TICKETS))
        assertEquals(2, s.cantidad(PestanaInspector.REALIZADAS))
        assertEquals(1, s.cantidad(PestanaInspector.ENCARGOS))
        assertEquals(1, s.noConformes)
        // Al abrir el panel sincroniza: descarga todas las inspecciones
        assertTrue("inspecciones(inspector=null)" in e.api.llamadas)

        vm.elegirPestana(PestanaInspector.REALIZADAS)
        assertEquals(PestanaInspector.REALIZADAS, vm.estado.value.pestana)
        assertEquals("Realizadas", PestanaInspector.REALIZADAS.etiqueta)
    }

    @Test
    fun sinSesionElPanelQuedaVacioYCerrarSesionAvisa() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.iniciarComo(INSPECTOR)
        e.inspecciones.guardar(inspeccion())
        val vm = InspectorViewModel(e.guiaRepository, e.ticketRepository, e.inspeccionRepository, e.sesion, e.sincronizacion)
        observar(vm.estado)
        assertEquals(1, vm.estado.value.encargos.size)

        var cerrada = false
        vm.cerrarSesion { cerrada = true }

        assertTrue(cerrada)
        assertNull(vm.estado.value.usuario)
        assertTrue(vm.estado.value.encargos.isEmpty())
        vm.sincronizarAhora()
    }

    @Test
    fun laBandejaTieneUnaSolaInspeccionPorTicketEnCualquierEstado() {
        val tickets = listOf(
            ticket(id = "t-1", numero = 1),
            ticket(id = "t-2", numero = 2),
            // En proceso y sin reporte del tecnico: igual se puede inspeccionar
            ticket(id = "t-3", numero = 3, estado = EstadoTicket.TRABAJO_EN_PROCESO),
            ticket(id = "t-4", numero = 4, estado = EstadoTicket.CERRADO),
            ticket(id = "t-5", numero = 5, estado = EstadoTicket.CANCELADO)
        )
        val guias = listOf(
            guia(id = "g-1", numero = 1, ticketId = "t-4"),
            guia(id = "g-2", numero = 2, ticketId = "t-4", latitud = null, longitud = null),
            guia(id = "g-3", numero = 3, ticketId = "t-2", latitud = null, longitud = null)
        )
        val inspecciones = listOf(
            // Encargo pendiente de OTRO inspector: t-1 sale de la bandeja de todos
            inspeccion(id = "i-1", ticketId = "t-1", inspectorCorreo = "otro@tactech.cl")
        )

        val disponibles = ticketsDisponibles(tickets, guias, inspecciones)

        assertEquals(listOf("t-2", "t-3", "t-4"), disponibles.map { it.ticket.id })
        // Sin reporte: se inspecciona sin distancia
        assertNull(disponibles.first { it.ticket.id == "t-3" }.ultimoReporte)
        // Se prefiere el ultimo reporte CON GPS para comparar
        assertEquals("g-1", disponibles.first { it.ticket.id == "t-4" }.ultimoReporte?.id)
        assertTrue(disponibles.first { it.ticket.id == "t-4" }.reporteConGps)
        // Si ninguno tiene GPS, se muestra el ultimo igual
        assertEquals("g-3", disponibles.first { it.ticket.id == "t-2" }.ultimoReporte?.id)
        assertFalse(disponibles.first { it.ticket.id == "t-2" }.reporteConGps)
    }

    @Test
    fun alEncargarUnTicketDesapareceDeLaBandejaDelInspector() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.iniciarComo(INSPECTOR)
        e.tickets.guardar(ticket())
        val vm = InspectorViewModel(e.guiaRepository, e.ticketRepository, e.inspeccionRepository, e.sesion, e.sincronizacion)
        observar(vm.estado)
        assertEquals(1, vm.estado.value.cantidad(PestanaInspector.TICKETS))
        assertEquals("Tickets", PestanaInspector.TICKETS.etiqueta)

        // El administrador lo encarga (llega por sincronizacion)
        e.inspeccionRepository.asignar("t-1", INSPECTOR.correo, INSPECTOR.nombre, ADMIN.correo, "Reclamo del cliente")

        assertEquals(0, vm.estado.value.cantidad(PestanaInspector.TICKETS))
        assertEquals(1, vm.estado.value.cantidad(PestanaInspector.ENCARGOS))
    }

    @Test
    fun ticketEnProcesoSinReporteSeInspeccionaSinDistancia() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.iniciarComo(INSPECTOR)
        e.tickets.guardar(ticket(estado = EstadoTicket.TRABAJO_EN_PROCESO))
        val vm = e.formulario("t-1", null)
        assertFalse(vm.estado.value.noEncontrado)
        assertNull(vm.estado.value.guia)

        vm.completar()
        vm.guardar()

        val guardada = e.inspecciones.todas.single()
        assertNull(guardada.guiaId)
        assertNull(guardada.distanciaMetros)
        assertEquals("t-1", guardada.ticketId)
    }

    @Test
    fun noSeInspeccionaDosVecesElMismoTicket() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.iniciarComo(INSPECTOR)
        e.tickets.guardar(ticket())
        val vm = e.formulario("t-1", null)
        vm.completar()
        // Otro inspector lo inspecciono mientras tanto (llego por sincronizacion)
        e.inspecciones.guardar(inspeccion(id = "i-9", inspectorCorreo = "otro@tactech.cl", resultado = ResultadoInspeccion.CONFORME))

        vm.guardar()

        assertEquals("Este ticket ya tiene una inspeccion", vm.estado.value.mensaje)
        assertFalse(vm.estado.value.guardado)
        assertEquals(1, e.inspecciones.todas.size)
    }

    // ---------- Inspeccion en terreno ----------

    private fun EntornoDePrueba.formulario(ticketId: String?, encargoId: String?) =
        FormularioInspeccionViewModel(ticketId, encargoId, guiaRepository, ticketRepository, inspeccionRepository, sesion)

    private fun FormularioInspeccionViewModel.completar() {
        cambiarResultado(ResultadoInspeccion.CONFORME)
        cambiarComentario("Equipo enfriando bien y area limpia")
        tomarFoto("content://foto/1")
        registrarUbicacion(-33.4182, -70.6044)
    }

    @Test
    fun inspeccionLibreDeUnTicketConReporte() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.iniciarComo(INSPECTOR)
        e.tickets.guardar(ticket())
        e.guias.guardar(guia())
        val vm = e.formulario("t-1", null)
        assertFalse(vm.estado.value.cargando)
        assertTrue(vm.estado.value.reporteConUbicacion)
        assertNull(vm.estado.value.distanciaMetros)

        vm.completar()
        assertEquals("Ubicacion registrada", vm.estado.value.mensaje)
        vm.mensajeMostrado()
        // Una milesima de grado de latitud: ~111 m
        assertEquals(111.0, vm.estado.value.distanciaMetros!!, 2.0)
        assertTrue(vm.estado.value.valido(CampoInspeccion.FOTO))
        vm.guardar()

        assertTrue(vm.estado.value.guardado)
        val guardada = e.inspecciones.todas.single()
        assertEquals("g-1", guardada.guiaId)
        assertNull(guardada.asignadaPor)
        assertEquals(EstadoInspeccion.REALIZADA, guardada.estado)
        assertTrue(guardada.pendienteSync)
    }

    @Test
    fun laFotoTraeLaUbicacionYMuestraLaProximidad() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.iniciarComo(INSPECTOR)
        e.tickets.guardar(ticket())
        e.guias.guardar(guia())
        val vm = e.formulario("t-1", null)

        // Mismo punto que el tecnico (+ ~11 m): coincide
        vm.agregarEvidencia("content://foto/1", -33.4173, -70.6044)

        val s = vm.estado.value
        assertEquals("content://foto/1", s.fotoUri)
        assertTrue(s.tieneUbicacion)
        assertEquals("Foto y ubicacion GPS registradas", s.mensaje)
        assertTrue(Distancia.coincide(s.distanciaMetros!!))
        assertTrue(s.valido(CampoInspeccion.FOTO))
        assertTrue(s.valido(CampoInspeccion.UBICACION))
    }

    @Test
    fun encargoSeComparaConElUltimoReporteConGps() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.iniciarComo(INSPECTOR)
        e.tickets.guardar(ticket())
        e.guias.guardar(guia(id = "g-1", numero = 1))
        e.guias.guardar(guia(id = "g-2", numero = 2, latitud = null, longitud = null))
        e.inspecciones.guardar(inspeccion(id = "i-1"))
        val vm = e.formulario(null, "i-1")
        assertEquals("i-1", vm.estado.value.encargo?.id)
        assertEquals("g-1", vm.estado.value.guia?.id)

        vm.completar()
        vm.guardar()

        val realizada = e.inspecciones.buscar("i-1")!!
        assertEquals(ResultadoInspeccion.CONFORME, realizada.resultado)
        assertEquals(ADMIN.correo, realizada.asignadaPor)
        assertNotNull(realizada.distanciaMetros)
    }

    @Test
    fun encargoSinReportesSeGuardaSinDistancia() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.iniciarComo(INSPECTOR)
        e.inspecciones.guardar(inspeccion(id = "i-1", ticketId = "t-sin-reportes"))
        val vm = e.formulario(null, "i-1")
        assertNull(vm.estado.value.guia)
        assertFalse(vm.estado.value.reporteConUbicacion)
        assertFalse(vm.estado.value.noEncontrado)

        vm.completar()
        vm.guardar()

        assertNull(e.inspecciones.buscar("i-1")!!.distanciaMetros)
    }

    @Test
    fun reporteOEncargoInexistente() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        assertTrue(e.formulario("no-existe", null).estado.value.noEncontrado)
        assertTrue(e.formulario(null, "no-existe").estado.value.noEncontrado)
        assertTrue(e.formulario(null, null).estado.value.noEncontrado)
    }

    @Test
    fun sinEvidenciaAvisaQueFalta() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.iniciarComo(INSPECTOR)
        e.tickets.guardar(ticket())
        e.guias.guardar(guia())
        val vm = e.formulario("t-1", null)

        vm.guardar()
        assertEquals("Falta la foto y tu ubicacion actual", vm.estado.value.mensaje)

        vm.tomarFoto("content://foto/1")
        vm.guardar()
        assertEquals("Falta registrar tu ubicacion actual", vm.estado.value.mensaje)

        vm.quitarFoto()
        vm.registrarUbicacion(-33.41, -70.60)
        vm.guardar()
        assertEquals("Falta la fotografia de la visita", vm.estado.value.mensaje)

        vm.tomarFoto("content://foto/2")
        vm.guardar()
        assertEquals("Revisa los campos marcados en rojo", vm.estado.value.mensaje)
        assertNotNull(vm.estado.value.error(CampoInspeccion.RESULTADO))
        assertTrue(e.inspecciones.todas.isEmpty())
    }

    @Test
    fun sesionExpiradaNoGuarda() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.tickets.guardar(ticket())
        e.guias.guardar(guia())
        val vm = e.formulario("t-1", null)

        vm.completar()
        vm.guardar()

        assertEquals("Tu sesion expiro; vuelve a ingresar", vm.estado.value.mensaje)
        assertFalse(vm.estado.value.guardado)
        assertTrue(e.inspecciones.todas.isEmpty())
    }

    // ---------- Encargo del administrador ----------

    private fun EntornoDePrueba.asignar() =
        AsignarInspeccionViewModel(usuarioRepository, ticketRepository, inspeccionRepository, sesion)

    @Test
    fun elAdministradorEncargaUnaInspeccion() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.iniciarComo(ADMIN)
        e.tickets.guardar(ticket())
        e.api.usuarios += usuarioDto(id = 5, nombre = "Inspector Demo", correo = INSPECTOR.correo, rol = Rol.INSPECTOR)
        e.api.usuarios += usuarioDto(id = 6, nombre = "Inspector Inactivo", correo = "baja@tactech.cl", rol = Rol.INSPECTOR, activo = false)
        val vm = e.asignar()
        assertFalse(vm.estado.value.cargando)
        assertEquals(1, vm.estado.value.tickets.size)
        assertEquals(listOf(INSPECTOR.correo), vm.estado.value.inspectores.map { it.correo })

        vm.elegirTicket(vm.estado.value.tickets.first())
        vm.elegirInspector(vm.estado.value.inspectores.first())
        vm.cambiarMotivo("Reclamo del cliente: sigue sin enfriar")
        assertTrue(vm.estado.value.valido(CampoAsignacion.MOTIVO))
        vm.guardar()

        assertTrue(vm.estado.value.guardado)
        val encargo = e.inspecciones.todas.single()
        assertEquals(ADMIN.correo, encargo.asignadaPor)
        assertEquals("Inspector Demo", encargo.inspectorNombre)
        assertEquals(EstadoInspeccion.ASIGNADA, encargo.estado)
    }

    @Test
    fun soloSeOfrecenTicketsSinInspeccionNiCancelados() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.iniciarComo(ADMIN)
        e.tickets.guardar(ticket(id = "t-1", numero = 1))
        e.tickets.guardar(ticket(id = "t-2", numero = 2))
        e.tickets.guardar(ticket(id = "t-3", numero = 3, estado = EstadoTicket.CANCELADO))
        e.tickets.guardar(ticket(id = "t-4", numero = 4, estado = EstadoTicket.TRABAJO_EN_PROCESO))
        // t-1 ya fue inspeccionado (realizada) y t-2 tiene un encargo pendiente
        e.inspecciones.guardar(inspeccion(id = "i-1", ticketId = "t-1", resultado = ResultadoInspeccion.CONFORME))
        e.inspecciones.guardar(inspeccion(id = "i-2", ticketId = "t-2"))

        val vm = e.asignar()

        assertEquals(listOf("t-4"), vm.estado.value.tickets.map { it.id })
    }

    @Test
    fun noSeEncargaUnTicketQueYaTieneInspeccion() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.iniciarComo(ADMIN)
        e.tickets.guardar(ticket())
        e.api.usuarios += usuarioDto(id = 5, nombre = "Inspector Demo", correo = INSPECTOR.correo, rol = Rol.INSPECTOR)
        val vm = e.asignar()
        vm.elegirTicket(vm.estado.value.tickets.first())
        vm.elegirInspector(vm.estado.value.inspectores.first())
        vm.cambiarMotivo("Segundo reclamo del cliente")
        // Mientras llenaba el formulario, llego por sincronizacion una inspeccion de ese ticket
        e.inspecciones.guardar(inspeccion(id = "i-1", resultado = ResultadoInspeccion.CONFORME))

        vm.guardar()

        assertEquals("Ese ticket ya tiene una inspeccion (asignada o realizada)", vm.estado.value.mensaje)
        assertFalse(vm.estado.value.guardado)
        assertFalse(vm.estado.value.guardando)
        assertEquals(1, e.inspecciones.todas.size)
    }

    @Test
    fun encargoIncompletoNoSeGuarda() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        val vm = e.asignar()

        vm.guardar()

        assertEquals("Revisa los campos marcados en rojo", vm.estado.value.mensaje)
        assertNotNull(vm.estado.value.error(CampoAsignacion.TICKET))
        assertNull(vm.estado.value.ticket)
        assertNull(vm.estado.value.inspector)
        vm.mensajeMostrado()
        assertNull(vm.estado.value.mensaje)
    }

    @Test
    fun sinConexionSePuedeReintentarCargarInspectores() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.api.fallaRed = IOException("sin red")
        val vm = e.asignar()
        assertNotNull(vm.estado.value.errorInspectores)

        e.api.fallaRed = null
        e.api.usuarios += usuarioDto(correo = INSPECTOR.correo, rol = Rol.INSPECTOR)
        vm.cargarInspectores()

        assertNull(vm.estado.value.errorInspectores)
        assertEquals(1, vm.estado.value.inspectores.size)
    }

    // ---------- Revision del administrador ----------

    @Test
    fun elAdministradorFiltraLasInspecciones() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.iniciarComo(ADMIN)
        e.tickets.guardar(ticket())
        e.inspecciones.guardar(inspeccion(id = "i-1"))
        e.inspecciones.guardar(inspeccion(id = "i-2", resultado = ResultadoInspeccion.CONFORME))
        e.inspecciones.guardar(inspeccion(id = "i-3", resultado = ResultadoInspeccion.NO_CONFORME))
        val vm = InspeccionesAdminViewModel(e.inspeccionRepository, e.ticketRepository, e.sincronizacion)
        observar(vm.estado)

        assertFalse(vm.estado.value.cargando)
        assertEquals(3, vm.estado.value.visibles.size)
        assertEquals(1, vm.estado.value.cantidad(FiltroInspeccion.ASIGNADAS))
        assertEquals(1, vm.estado.value.cantidad(FiltroInspeccion.CONFORMES))
        assertEquals(1, vm.estado.value.cantidad(FiltroInspeccion.NO_CONFORMES))
        assertTrue("inspecciones(inspector=null)" in e.api.llamadas)

        vm.elegirFiltro(FiltroInspeccion.NO_CONFORMES)
        assertEquals(listOf("i-3"), vm.estado.value.visibles.map { it.inspeccion.id })
        assertEquals("No conformes", FiltroInspeccion.NO_CONFORMES.etiqueta)
        vm.sincronizarAhora()
    }

    // ---------- Detalle ----------

    @Test
    fun detalleConTicketYReporte() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.tickets.guardar(ticket())
        e.guias.guardar(guia())
        e.inspecciones.guardar(inspeccion(guiaId = "g-1", resultado = ResultadoInspeccion.CONFORME))
        val vm = DetalleInspeccionViewModel("i-1", e.inspeccionRepository, e.ticketRepository, e.guiaRepository)
        observar(vm.estado)

        assertFalse(vm.estado.value.cargando)
        assertEquals("i-1", vm.estado.value.inspeccion?.id)
        assertEquals(1, vm.estado.value.ticket?.numero)
        assertEquals("g-1", vm.estado.value.guia?.id)
    }

    @Test
    fun detalleSinReporteOInexistente() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.inspecciones.guardar(inspeccion())
        val sinReporte = DetalleInspeccionViewModel("i-1", e.inspeccionRepository, e.ticketRepository, e.guiaRepository)
        val inexistente = DetalleInspeccionViewModel("no-existe", e.inspeccionRepository, e.ticketRepository, e.guiaRepository)
        observar(sinReporte.estado)
        observar(inexistente.estado)

        assertNull(sinReporte.estado.value.guia)
        assertNull(sinReporte.estado.value.ticket)
        assertNotNull(sinReporte.estado.value.inspeccion)
        assertFalse(inexistente.estado.value.cargando)
        assertNull(inexistente.estado.value.inspeccion)
    }
}

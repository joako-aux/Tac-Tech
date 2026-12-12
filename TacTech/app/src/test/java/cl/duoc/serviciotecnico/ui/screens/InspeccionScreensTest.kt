package cl.duoc.serviciotecnico.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Policy
import cl.duoc.serviciotecnico.domain.model.EstadoTicket
import cl.duoc.serviciotecnico.domain.model.ResultadoInspeccion
import cl.duoc.serviciotecnico.domain.model.Rol
import cl.duoc.serviciotecnico.testutil.ADMIN
import cl.duoc.serviciotecnico.testutil.INSPECTOR
import cl.duoc.serviciotecnico.testutil.PruebaDePantalla
import cl.duoc.serviciotecnico.testutil.guia
import cl.duoc.serviciotecnico.testutil.inspeccion
import cl.duoc.serviciotecnico.testutil.ticket
import cl.duoc.serviciotecnico.testutil.usuarioDto
import cl.duoc.serviciotecnico.ui.viewmodel.AsignarInspeccionViewModel
import cl.duoc.serviciotecnico.ui.viewmodel.DetalleInspeccionViewModel
import cl.duoc.serviciotecnico.ui.viewmodel.FormularioInspeccionViewModel
import cl.duoc.serviciotecnico.ui.viewmodel.InspeccionesAdminViewModel
import cl.duoc.serviciotecnico.ui.viewmodel.InspectorViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException

/** Pantallas del Inspector de area y de la revision de inspecciones del administrador. */
@RunWith(RobolectricTestRunner::class)
class InspeccionScreensTest : PruebaDePantalla() {

    private val navegacion = mutableListOf<String>()

    private fun conDatos() {
        e.tickets.guardar(ticket())
        e.guias.guardar(guia(id = "g-1", numero = 1))
        e.guias.guardar(guia(id = "g-2", numero = 2, latitud = null, longitud = null))
    }

    // ---------- Panel del inspector ----------

    private fun abrirPanel() {
        sesion(INSPECTOR)
        val vm = InspectorViewModel(e.guiaRepository, e.ticketRepository, e.inspeccionRepository, e.sesion, e.sincronizacion)
        mostrar {
            InspectorHomeScreen(
                onInspeccionar = { guia, encargo -> navegacion += "inspeccionar:$guia:$encargo" },
                onAbrirInspeccion = { navegacion += "detalle:$it" },
                onSesionCerrada = { navegacion += "salir" },
                onPerfil = { navegacion += "perfil" },
                vm = vm
            )
        }
        esperarTexto("Panel inspector")
    }

    @Test
    fun elInspectorAtiendeUnEncargoYEligeTicketsLibremente() {
        // t-1: encargo del administrador -> NO aparece en "Tickets" (una sola inspeccion por ticket)
        conDatos()
        // t-2: ya inspeccionado -> tampoco aparece
        e.tickets.guardar(ticket(id = "t-2", numero = 2))
        // t-3: con reporte con GPS; t-4: en proceso y sin reporte -> ambos disponibles
        e.tickets.guardar(ticket(id = "t-3", numero = 3, titulo = "Ruido en compresor"))
        e.guias.guardar(guia(id = "g-3", numero = 3, ticketId = "t-3"))
        e.tickets.guardar(ticket(id = "t-4", numero = 4, titulo = "Fuga de gas", estado = EstadoTicket.TRABAJO_EN_PROCESO))
        e.inspecciones.guardar(inspeccion(id = "i-1"))
        e.inspecciones.guardar(
            inspeccion(id = "i-2", ticketId = "t-2", asignadaPor = null,
                resultado = ResultadoInspeccion.NO_CONFORME, distanciaMetros = 42.0)
        )
        abrirPanel()

        esperarTexto("Motivo: Reclamo del cliente")
        existe("Pendiente de visita")
        tocar("Motivo: Reclamo del cliente")

        tocar("Tickets (2)")
        noExiste("Ticket N° 1 · Equipo no enfria")
        existe("Trabajo en proceso")
        existe("El tecnico aun no emite reporte")
        existeIcono("Reporte con GPS")
        existeIcono("Sin GPS del tecnico")
        tocar("Ticket N° 4 · Fuga de gas")

        tocar("Realizadas (1)")
        esperarTexto("Ubicacion coincide con la del tecnico (42 m)")
        existe("No conforme")
        tocar("Ubicacion coincide con la del tecnico (42 m)")

        tocarIcono("Mi perfil")
        assertEquals(listOf("inspeccionar:null:i-1", "inspeccionar:t-4:null", "detalle:i-2", "perfil"), navegacion)
    }

    @Test
    fun panelVacioYCerrarSesion() {
        abrirPanel()
        existe("No tienes encargos", parcial = true)
        tocar("Tickets (0)")
        existe("No hay tickets pendientes de fiscalizar.")
        tocar("Realizadas (0)")
        existe("Aun no realizas inspecciones.")

        tocarIcono("Cerrar sesion")
        tocarEnDialogo("Salir")

        esperar { "salir" in navegacion }
    }

    @Test
    fun cancelarElCierreDeSesion() {
        abrirPanel()
        tocarIcono("Cerrar sesion")
        tocarEnDialogo("Cancelar")
        assertTrue(!hayDialogo())
    }

    // ---------- Inspeccion en terreno ----------

    private fun formulario(ticketId: String?, encargoId: String?) =
        FormularioInspeccionViewModel(ticketId, encargoId, e.guiaRepository, e.ticketRepository, e.inspeccionRepository, e.sesion)

    @Test
    fun inspeccionCompletaSeGuarda() {
        sesion(INSPECTOR)
        conDatos()
        var volvio = false
        val vm = formulario("t-1", null)
        // Camara + GPS son recursos nativos: se simula lo que entrega BotonDeFotoConUbicacion
        vm.agregarEvidencia("content://foto/inspeccion", -33.4182, -70.6044)
        mostrar { FormularioInspeccionScreen(ticketId = "t-1", encargoId = null, onVolver = { volvio = true }, vm = vm) }

        esperarTexto("Inspeccion en terreno")
        existe("Ticket N° 1 · Clinica Las Condes")
        existe("Carlos Lobos")
        existe("Tu ubicacion al tomar la foto")
        // ~111 m del punto del tecnico: no coincide
        existe("A 111 m del punto donde el tecnico tomo su foto")
        existe("Tomar otra fotografia")
        noExiste("Registrar mi ubicacion")

        tocar("Conforme")
        escribir("Comentario", "Equipo enfriando bien y area limpia")
        tocarBoton("Guardar inspeccion")

        esperar { volvio }
        assertEquals(ResultadoInspeccion.CONFORME, e.inspecciones.todas.single().resultado)
    }

    @Test
    fun sinEvidenciaAvisaLoQueFalta() {
        sesion(INSPECTOR)
        conDatos()
        // Ticket en proceso, el tecnico aun sin reporte
        e.tickets.guardar(ticket(id = "t-5", numero = 5, estado = EstadoTicket.TRABAJO_EN_PROCESO))
        val vm = formulario("t-5", null)
        mostrar { FormularioInspeccionScreen(ticketId = "t-5", encargoId = null, onVolver = {}, vm = vm) }

        esperarTexto("El tecnico aun no emite reporte", parcial = true)
        existe("Trabajo en proceso")
        existe("Tomar fotografia")
        existe("La ubicacion GPS se registra automaticamente al tomar la foto")
        tocar("No conforme")
        tocarBoton("Guardar inspeccion")

        esperarTexto("Falta la foto y tu ubicacion actual")
    }

    @Test
    fun encargoSinReportesSeAvisa() {
        sesion(INSPECTOR)
        e.inspecciones.guardar(inspeccion(id = "i-1", ticketId = "t-sin-reportes"))
        val vm = formulario(null, "i-1")
        vm.agregarEvidencia("content://foto/encargo", -33.41, -70.60)
        mostrar { FormularioInspeccionScreen(ticketId = null, encargoId = "i-1", onVolver = {}, vm = vm) }

        esperarTexto("El tecnico aun no emite reporte", parcial = true)
        existe("Encargo del administrador")
        existe("Sin coordenadas del tecnico para comparar")
    }

    @Test
    fun trabajoInexistente() {
        val vm = formulario("no-existe", null)
        mostrar { FormularioInspeccionScreen(ticketId = "no-existe", encargoId = null, onVolver = {}, vm = vm) }
        esperarTexto("No se encontro el trabajo")
    }

    // ---------- Encargar inspeccion (administrador) ----------

    @Test
    fun elAdministradorEncargaUnaInspeccion() {
        sesion(ADMIN)
        e.tickets.guardar(ticket())
        e.api.usuarios += usuarioDto(id = 5, nombre = "Inspector Demo", correo = INSPECTOR.correo, rol = Rol.INSPECTOR)
        var volvio = false
        val vm = AsignarInspeccionViewModel(e.usuarioRepository, e.ticketRepository, e.inspeccionRepository, e.sesion)
        mostrar { AsignarInspeccionScreen(onVolver = { volvio = true }, vm = vm) }
        esperarTexto("Urgencias o reclamos de clientes")

        tocar("Selecciona una opcion")
        tocar("N° 1 · Equipo no enfria · Clinica Las Condes")
        tocar("Selecciona una opcion")
        tocar("Inspector Demo · inspector@tactech.cl")
        escribir("Motivo del encargo", "Reclamo del cliente: sigue sin enfriar")
        tocarBoton("Encargar inspeccion")

        esperar { volvio }
        assertEquals(ADMIN.correo, e.inspecciones.todas.single().asignadaPor)
    }

    @Test
    fun encargoIncompletoYSinConexion() {
        e.api.fallaRed = IOException("sin red")
        val vm = AsignarInspeccionViewModel(e.usuarioRepository, e.ticketRepository, e.inspeccionRepository, e.sesion)
        mostrar { AsignarInspeccionScreen(onVolver = {}, vm = vm) }
        esperarTexto("Reintentar")

        tocarBoton("Encargar inspeccion")
        esperarTexto("Revisa los campos marcados en rojo")

        e.api.fallaRed = null
        tocar("Reintentar")
        esperar { vm.estado.value.errorInspectores == null }
    }

    // ---------- Revision del administrador ----------

    @Test
    fun elAdministradorRevisaYFiltraLasInspecciones() {
        sesion(ADMIN)
        e.tickets.guardar(ticket())
        e.inspecciones.guardar(inspeccion(id = "i-1"))
        e.inspecciones.guardar(inspeccion(id = "i-2", resultado = ResultadoInspeccion.CONFORME, asignadaPor = null))
        e.inspecciones.guardar(inspeccion(id = "i-3", ticketId = "t-x", resultado = ResultadoInspeccion.NO_CONFORME))
        val vm = InspeccionesAdminViewModel(e.inspeccionRepository, e.ticketRepository, e.sincronizacion)
        mostrar {
            InspeccionesAdminScreen(onVolver = {}, onAsignar = {}, onAbrirInspeccion = { navegacion += it }, vm = vm)
        }
        esperarTexto("Inspector: Inspector Demo")
        existe("Sin reporte con GPS para comparar")
        existe("Ticket por sincronizar")

        tocar("Conformes (1)")
        noExiste("Pendiente de visita")
        tocar("Sin reporte con GPS para comparar")
        tocar("Asignadas (1)")
        existe("Pendiente de visita")

        assertEquals(listOf("i-2"), navegacion)
    }

    @Test
    fun sinInspecciones() {
        val vm = InspeccionesAdminViewModel(e.inspeccionRepository, e.ticketRepository, e.sincronizacion)
        mostrar { InspeccionesAdminScreen(onVolver = {}, onAsignar = {}, onAbrirInspeccion = {}, vm = vm) }
        esperarTexto("Sin inspecciones")
    }

    // ---------- Detalle ----------

    @Test
    fun detalleDeUnaInspeccionRealizada() {
        conDatos()
        e.inspecciones.guardar(
            inspeccion(guiaId = "g-1", resultado = ResultadoInspeccion.NO_CONFORME, distanciaMetros = 1_234.0)
        )
        val vm = DetalleInspeccionViewModel("i-1", e.inspeccionRepository, e.ticketRepository, e.guiaRepository)
        mostrar { DetalleInspeccionScreen(inspeccionId = "i-1", onVolver = {}, vm = vm) }

        esperarTexto("A 1,2 km del punto donde el tecnico tomo su foto")
        existe("Ticket N° 1 · Clinica Las Condes")
        existe("Donde estaba el inspector")
        existe("N° 1 · Carlos Lobos")
        existe("Equipo funcionando y area limpia")
        existe("Foto del inspector")
        existe("Reclamo del cliente")
    }

    @Test
    fun detalleDeUnEncargoPendienteYDeUnaInexistente() {
        e.inspecciones.guardar(inspeccion(asignadaPor = null))
        val vm = DetalleInspeccionViewModel("i-1", e.inspeccionRepository, e.ticketRepository, e.guiaRepository)
        mostrar { DetalleInspeccionScreen(inspeccionId = "i-1", onVolver = {}, vm = vm) }
        esperarTexto("Pendiente de visita")
        noExiste("Foto del inspector")
    }

    @Test
    fun detalleInexistente() {
        val vm = DetalleInspeccionViewModel("no-existe", e.inspeccionRepository, e.ticketRepository, e.guiaRepository)
        mostrar { DetalleInspeccionScreen(inspeccionId = "no-existe", onVolver = {}, vm = vm) }
        esperarTexto("No se encontro la inspeccion")
    }

    @Test
    fun elInspectorTieneSuIconoEnUsuarios() {
        assertEquals(Icons.Outlined.Policy, iconoDeRol(Rol.INSPECTOR.name))
    }
}

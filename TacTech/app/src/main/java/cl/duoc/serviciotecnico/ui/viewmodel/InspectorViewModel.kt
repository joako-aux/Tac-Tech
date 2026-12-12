package cl.duoc.serviciotecnico.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.duoc.serviciotecnico.ServicioTecnicoApp
import cl.duoc.serviciotecnico.data.local.entity.Guia
import cl.duoc.serviciotecnico.data.local.entity.Inspeccion
import cl.duoc.serviciotecnico.data.local.entity.Ticket
import cl.duoc.serviciotecnico.data.repository.EstadoSync
import cl.duoc.serviciotecnico.data.repository.GuiaRepository
import cl.duoc.serviciotecnico.data.repository.InspeccionRepository
import cl.duoc.serviciotecnico.data.repository.SesionRepository
import cl.duoc.serviciotecnico.data.repository.SincronizacionRepository
import cl.duoc.serviciotecnico.data.repository.TicketRepository
import cl.duoc.serviciotecnico.domain.model.EstadoTicket
import cl.duoc.serviciotecnico.domain.model.ResultadoInspeccion
import cl.duoc.serviciotecnico.domain.model.Usuario
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Inspeccion junto con el ticket al que pertenece (para mostrar numero y cliente). */
data class InspeccionConTicket(val inspeccion: Inspeccion, val ticket: Ticket?)

/**
 * Ticket que el inspector puede elegir libremente para fiscalizar, en cualquier estado
 * (aunque el tecnico aun no emita reporte). [ultimoReporte] es el ultimo reporte del tecnico,
 * preferentemente con GPS, contra el que se compara la ubicacion; null si no hay.
 */
data class TicketParaInspeccionar(val ticket: Ticket, val ultimoReporte: Guia?) {
    val reporteConGps: Boolean get() = ultimoReporte?.latitud != null && ultimoReporte.longitud != null
}

/** Las tres listas del panel del inspector. */
enum class PestanaInspector(val etiqueta: String) {
    ENCARGOS("Encargos"),
    TICKETS("Tickets"),
    REALIZADAS("Realizadas")
}

data class InspectorUiState(
    val cargando: Boolean = true,
    val usuario: Usuario? = null,
    val pestana: PestanaInspector = PestanaInspector.ENCARGOS,
    /** Inspecciones que el administrador le encargo y aun no realiza. */
    val encargos: List<InspeccionConTicket> = emptyList(),
    /** Tickets sin ninguna inspeccion (asignada o realizada): una sola inspeccion por ticket. */
    val tickets: List<TicketParaInspeccionar> = emptyList(),
    val realizadas: List<InspeccionConTicket> = emptyList(),
    val sync: EstadoSync = EstadoSync()
) {
    fun cantidad(p: PestanaInspector): Int = when (p) {
        PestanaInspector.ENCARGOS -> encargos.size
        PestanaInspector.TICKETS -> tickets.size
        PestanaInspector.REALIZADAS -> realizadas.size
    }

    val noConformes: Int get() = realizadas.count { it.inspeccion.resultado == ResultadoInspeccion.NO_CONFORME }
}

/**
 * Panel del Inspector de area. Puede elegir libremente cualquier ticket para fiscalizar
 * (visita imprevista, este como este el trabajo del tecnico) o atender los encargos del
 * administrador (urgencias o reclamos). Cada ticket se inspecciona una sola vez.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class InspectorViewModel(
    guiaRepository: GuiaRepository,
    ticketRepository: TicketRepository,
    inspeccionRepository: InspeccionRepository,
    private val sesionRepository: SesionRepository,
    private val sincronizacion: SincronizacionRepository
) : ViewModel() {

    private val pestana = MutableStateFlow(PestanaInspector.ENCARGOS)

    // Solo sus inspecciones. Si cambia la sesion, la consulta cambia sola.
    private val misInspecciones = sesionRepository.sesion.flatMapLatest { usuario ->
        if (usuario == null) flowOf<Pair<Usuario?, List<Inspeccion>>>(null to emptyList())
        else inspeccionRepository.observarDeInspector(usuario.correo).map { usuario to it }
    }

    // Las suyas (encargos y realizadas) + las de todos (para no repetir un ticket ya inspeccionado)
    private val inspecciones = combine(misInspecciones, inspeccionRepository.observarTodas()) { (usuario, mias), todas ->
        Triple(usuario, mias, todas)
    }

    val estado: StateFlow<InspectorUiState> = combine(
        inspecciones,
        guiaRepository.observarTodas(),
        ticketRepository.observarTickets(),
        pestana,
        sincronizacion.estado
    ) { (usuario, inspecciones, todas), guias, tickets, pestanaActual, sync ->
        val ticketPorId = tickets.associateBy { it.id }
        InspectorUiState(
            cargando = false,
            usuario = usuario,
            pestana = pestanaActual,
            encargos = inspecciones.filterNot { it.realizada }.map { InspeccionConTicket(it, ticketPorId[it.ticketId]) },
            tickets = if (usuario == null) emptyList() else ticketsDisponibles(tickets, guias, todas),
            realizadas = inspecciones.filter { it.realizada }.map { InspeccionConTicket(it, ticketPorId[it.ticketId]) },
            sync = sync
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = InspectorUiState()
    )

    init {
        // Al entrar se descargan los reportes de todos los tecnicos y sus encargos
        sincronizarAhora()
    }

    fun elegirPestana(nueva: PestanaInspector) {
        pestana.value = nueva
    }

    fun sincronizarAhora() {
        viewModelScope.launch { sincronizacion.sincronizar() }
    }

    fun cerrarSesion(alTerminar: () -> Unit) {
        viewModelScope.launch {
            sesionRepository.cerrarSesion()
            alTerminar()
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as ServicioTecnicoApp
                InspectorViewModel(
                    app.guiaRepository,
                    app.ticketRepository,
                    app.inspeccionRepository,
                    app.sesionRepository,
                    app.sincronizacionRepository
                )
            }
        }
    }
}

/**
 * Bandeja "Tickets" del inspector. Regla: **una sola inspeccion por ticket**.
 * - Aparecen todos los tickets, en cualquier estado del trabajo del tecnico (abierto, en
 *   proceso, cerrado...), tengan o no reporte. Solo se excluyen los cancelados.
 * - Se excluye cualquier ticket que ya tenga una inspeccion, asignada o realizada, de
 *   cualquier inspector (un encargo del administrador lo saca de la bandeja de todos).
 *
 * @param inspecciones todas las inspecciones conocidas (no solo las del inspector).
 */
internal fun ticketsDisponibles(
    tickets: List<Ticket>,
    guias: List<Guia>,
    inspecciones: List<Inspeccion>
): List<TicketParaInspeccionar> {
    val conInspeccion = inspecciones.map { it.ticketId }.toSet()
    val reportesPorTicket = guias.groupBy { it.ticketId }
    return tickets
        .filter { it.estado != EstadoTicket.CANCELADO && it.id !in conInspeccion }
        .map { t ->
            val reportes = reportesPorTicket[t.id].orEmpty()
            val ultimo = reportes.filter { it.latitud != null && it.longitud != null }.maxByOrNull { it.numero }
                ?: reportes.maxByOrNull { it.numero }
            TicketParaInspeccionar(t, ultimo)
        }
}

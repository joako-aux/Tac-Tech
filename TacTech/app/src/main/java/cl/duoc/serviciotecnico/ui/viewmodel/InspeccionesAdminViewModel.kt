package cl.duoc.serviciotecnico.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.duoc.serviciotecnico.ServicioTecnicoApp
import cl.duoc.serviciotecnico.data.local.entity.Inspeccion
import cl.duoc.serviciotecnico.data.repository.EstadoSync
import cl.duoc.serviciotecnico.data.repository.InspeccionRepository
import cl.duoc.serviciotecnico.data.repository.SincronizacionRepository
import cl.duoc.serviciotecnico.data.repository.TicketRepository
import cl.duoc.serviciotecnico.domain.model.ResultadoInspeccion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Filtros del listado de inspecciones del administrador. */
enum class FiltroInspeccion(val etiqueta: String) {
    TODAS("Todas"),
    ASIGNADAS("Asignadas"),
    CONFORMES("Conformes"),
    NO_CONFORMES("No conformes");

    fun incluye(i: Inspeccion): Boolean = when (this) {
        TODAS -> true
        ASIGNADAS -> !i.realizada
        CONFORMES -> i.resultado == ResultadoInspeccion.CONFORME
        NO_CONFORMES -> i.resultado == ResultadoInspeccion.NO_CONFORME
    }
}

data class InspeccionesAdminUiState(
    val cargando: Boolean = true,
    val filtro: FiltroInspeccion = FiltroInspeccion.TODAS,
    val todas: List<InspeccionConTicket> = emptyList(),
    val sync: EstadoSync = EstadoSync()
) {
    val visibles: List<InspeccionConTicket> get() = todas.filter { filtro.incluye(it.inspeccion) }
    fun cantidad(f: FiltroInspeccion): Int = todas.count { f.incluye(it.inspeccion) }
}

/**
 * El administrador revisa todas las inspecciones: quien fiscalizo, el resultado y la
 * distancia entre el inspector y el lugar del reporte del tecnico. Tambien encarga nuevas.
 */
class InspeccionesAdminViewModel(
    inspeccionRepository: InspeccionRepository,
    ticketRepository: TicketRepository,
    private val sincronizacion: SincronizacionRepository
) : ViewModel() {

    private val filtro = MutableStateFlow(FiltroInspeccion.TODAS)

    val estado: StateFlow<InspeccionesAdminUiState> = combine(
        inspeccionRepository.observarTodas(),
        ticketRepository.observarTickets(),
        filtro,
        sincronizacion.estado
    ) { inspecciones, tickets, filtroActual, sync ->
        val ticketPorId = tickets.associateBy { it.id }
        InspeccionesAdminUiState(
            cargando = false,
            filtro = filtroActual,
            todas = inspecciones.map { InspeccionConTicket(it, ticketPorId[it.ticketId]) },
            sync = sync
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = InspeccionesAdminUiState()
    )

    init {
        sincronizarAhora()
    }

    fun elegirFiltro(nuevo: FiltroInspeccion) {
        filtro.value = nuevo
    }

    fun sincronizarAhora() {
        viewModelScope.launch { sincronizacion.sincronizar() }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as ServicioTecnicoApp
                InspeccionesAdminViewModel(app.inspeccionRepository, app.ticketRepository, app.sincronizacionRepository)
            }
        }
    }
}

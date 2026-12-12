package cl.duoc.serviciotecnico.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.duoc.serviciotecnico.ServicioTecnicoApp
import cl.duoc.serviciotecnico.data.local.entity.Guia
import cl.duoc.serviciotecnico.data.local.entity.Inspeccion
import cl.duoc.serviciotecnico.data.local.entity.Ticket
import cl.duoc.serviciotecnico.data.repository.GuiaRepository
import cl.duoc.serviciotecnico.data.repository.InspeccionRepository
import cl.duoc.serviciotecnico.data.repository.TicketRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

data class DetalleInspeccionUiState(
    val cargando: Boolean = true,
    val inspeccion: Inspeccion? = null,
    val ticket: Ticket? = null,
    /** Reporte del tecnico con el que se comparo la ubicacion. */
    val guia: Guia? = null
)

/** Detalle de una inspeccion: lo ven el administrador y el inspector que la realizo. */
@OptIn(ExperimentalCoroutinesApi::class)
class DetalleInspeccionViewModel(
    inspeccionId: String,
    inspeccionRepository: InspeccionRepository,
    ticketRepository: TicketRepository,
    guiaRepository: GuiaRepository
) : ViewModel() {

    val estado: StateFlow<DetalleInspeccionUiState> = inspeccionRepository.observar(inspeccionId)
        .flatMapLatest { inspeccion ->
            if (inspeccion == null) {
                flowOf(DetalleInspeccionUiState(cargando = false))
            } else {
                val guia = inspeccion.guiaId?.let { guiaRepository.observarGuia(it) } ?: flowOf(null)
                combine(ticketRepository.observarTicket(inspeccion.ticketId), guia) { ticket, reporte ->
                    DetalleInspeccionUiState(cargando = false, inspeccion = inspeccion, ticket = ticket, guia = reporte)
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetalleInspeccionUiState())

    companion object {
        fun factory(inspeccionId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as ServicioTecnicoApp
                DetalleInspeccionViewModel(inspeccionId, app.inspeccionRepository, app.ticketRepository, app.guiaRepository)
            }
        }
    }
}

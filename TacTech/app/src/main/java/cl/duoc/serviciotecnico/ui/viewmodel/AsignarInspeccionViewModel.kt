package cl.duoc.serviciotecnico.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.duoc.serviciotecnico.ServicioTecnicoApp
import cl.duoc.serviciotecnico.data.local.entity.Ticket
import cl.duoc.serviciotecnico.data.remote.Resultado
import cl.duoc.serviciotecnico.data.remote.dto.UsuarioDto
import cl.duoc.serviciotecnico.data.repository.InspeccionRepository
import cl.duoc.serviciotecnico.data.repository.SesionRepository
import cl.duoc.serviciotecnico.data.repository.TicketRepository
import cl.duoc.serviciotecnico.data.repository.UsuarioRepository
import cl.duoc.serviciotecnico.domain.model.EstadoTicket
import cl.duoc.serviciotecnico.domain.model.Rol
import cl.duoc.serviciotecnico.domain.validation.CampoAsignacion
import cl.duoc.serviciotecnico.domain.validation.ValidadorAsignacion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AsignarInspeccionUiState(
    val tickets: List<Ticket> = emptyList(),
    val ticketId: String? = null,
    val inspectores: List<UsuarioDto> = emptyList(),
    val inspectorCorreo: String? = null,
    val motivo: String = "",
    val cargando: Boolean = true,
    val errorInspectores: String? = null,
    val guardando: Boolean = false,
    val guardado: Boolean = false,
    val mensaje: String? = null,
    val formulario: EstadoFormulario<CampoAsignacion> = EstadoFormulario()
) {
    val ticket: Ticket? get() = tickets.firstOrNull { it.id == ticketId }
    val inspector: UsuarioDto? get() = inspectores.firstOrNull { it.correo == inspectorCorreo }
    fun error(campo: CampoAsignacion): String? = formulario.error(campo)
    fun valido(campo: CampoAsignacion): Boolean = formulario.correcto(campo)
}

/**
 * El administrador encarga una inspeccion ante una urgencia o un reclamo del cliente.
 * La lista de inspectores viene del servidor; el encargo se guarda en el telefono y se
 * sincroniza, y le aparece al inspector en su pestaña "Encargos".
 *
 * Una sola inspeccion por ticket: solo se ofrecen tickets sin inspeccion (ni asignada ni
 * realizada) y que no esten cancelados.
 */
class AsignarInspeccionViewModel(
    private val usuarioRepository: UsuarioRepository,
    private val ticketRepository: TicketRepository,
    private val inspeccionRepository: InspeccionRepository,
    private val sesionRepository: SesionRepository
) : ViewModel() {

    private val _estado = MutableStateFlow(AsignarInspeccionUiState())
    val estado: StateFlow<AsignarInspeccionUiState> = _estado.asStateFlow()

    init {
        validar()
        viewModelScope.launch {
            val conInspeccion = inspeccionRepository.observarTodas().first().map { it.ticketId }.toSet()
            val tickets = ticketRepository.observarTickets().first()
                .filter { it.estado != EstadoTicket.CANCELADO && it.id !in conInspeccion }
            _estado.update { it.copy(tickets = tickets) }
        }
        cargarInspectores()
    }

    /** Solo inspectores activos; si no hay conexion se puede reintentar. */
    fun cargarInspectores() {
        _estado.update { it.copy(cargando = true, errorInspectores = null) }
        viewModelScope.launch {
            when (val r = usuarioRepository.listar(Rol.INSPECTOR)) {
                is Resultado.Exito -> _estado.update { it.copy(cargando = false, inspectores = r.dato.filter { u -> u.activo }) }
                is Resultado.Error -> _estado.update { it.copy(cargando = false, errorInspectores = r.mensaje) }
            }
        }
    }

    fun elegirTicket(ticket: Ticket) {
        _estado.update { it.copy(ticketId = ticket.id, formulario = it.formulario.tocar(CampoAsignacion.TICKET)) }
        validar()
    }

    fun elegirInspector(inspector: UsuarioDto) {
        _estado.update { it.copy(inspectorCorreo = inspector.correo, formulario = it.formulario.tocar(CampoAsignacion.INSPECTOR)) }
        validar()
    }

    fun cambiarMotivo(valor: String) {
        _estado.update { it.copy(motivo = valor, formulario = it.formulario.tocar(CampoAsignacion.MOTIVO)) }
        validar()
    }

    fun mensajeMostrado() = _estado.update { it.copy(mensaje = null) }

    private fun validar() {
        _estado.update {
            it.copy(formulario = it.formulario.conErrores(ValidadorAsignacion.validar(it.ticketId, it.inspectorCorreo, it.motivo)))
        }
    }

    fun guardar() {
        _estado.update { it.copy(formulario = it.formulario.enviar()) }
        val s = _estado.value
        if (s.guardando) return
        val ticketId = s.ticketId
        val inspector = s.inspector
        if (!s.formulario.esValido || ticketId == null || inspector == null) {
            _estado.update { it.copy(mensaje = "Revisa los campos marcados en rojo") }
            return
        }
        _estado.update { it.copy(guardando = true) }
        viewModelScope.launch {
            // Una sola inspeccion por ticket (por si llego una por sincronizacion mientras tanto)
            if (inspeccionRepository.observarPorTicket(ticketId).first().isNotEmpty()) {
                _estado.update {
                    it.copy(guardando = false, mensaje = "Ese ticket ya tiene una inspeccion (asignada o realizada)")
                }
                return@launch
            }
            val admin = sesionRepository.usuarioActual()
            inspeccionRepository.asignar(
                ticketId = ticketId,
                inspectorCorreo = inspector.correo,
                inspectorNombre = inspector.nombre,
                asignadaPor = admin?.correo.orEmpty(),
                motivo = s.motivo
            )
            _estado.update { it.copy(guardando = false, guardado = true) }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as ServicioTecnicoApp
                AsignarInspeccionViewModel(
                    app.usuarioRepository, app.ticketRepository, app.inspeccionRepository, app.sesionRepository
                )
            }
        }
    }
}

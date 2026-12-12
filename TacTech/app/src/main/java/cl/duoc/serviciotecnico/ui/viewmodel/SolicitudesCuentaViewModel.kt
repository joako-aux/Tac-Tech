package cl.duoc.serviciotecnico.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.duoc.serviciotecnico.ServicioTecnicoApp
import cl.duoc.serviciotecnico.data.remote.Resultado
import cl.duoc.serviciotecnico.data.remote.dto.UsuarioDto
import cl.duoc.serviciotecnico.data.repository.SesionRepository
import cl.duoc.serviciotecnico.data.repository.UsuarioRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SolicitudesCuentaUiState(
    val cargando: Boolean = true,
    val solicitudes: List<UsuarioDto> = emptyList(),
    /** Id de la solicitud que se esta aprobando o rechazando (deshabilita sus botones). */
    val procesando: Long? = null,
    val error: String? = null,
    val mensaje: String? = null
)

/**
 * Solicitudes de cuenta del registro publico. Las ve y resuelve el administrador principal
 * o un administrador al que el principal le dio el permiso de aprobar.
 */
class SolicitudesCuentaViewModel(
    private val usuarioRepository: UsuarioRepository,
    private val sesionRepository: SesionRepository
) : ViewModel() {

    private val _estado = MutableStateFlow(SolicitudesCuentaUiState())
    val estado: StateFlow<SolicitudesCuentaUiState> = _estado.asStateFlow()

    init {
        cargar()
    }

    fun cargar() {
        _estado.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            val aprobador = sesionRepository.usuarioActual()?.correo.orEmpty()
            when (val r = usuarioRepository.pendientes(aprobador)) {
                is Resultado.Exito -> _estado.update { it.copy(cargando = false, solicitudes = r.dato) }
                is Resultado.Error -> _estado.update { it.copy(cargando = false, error = r.mensaje) }
            }
        }
    }

    fun aprobar(solicitud: UsuarioDto) = resolver(solicitud, aprobar = true)

    fun rechazar(solicitud: UsuarioDto) = resolver(solicitud, aprobar = false)

    private fun resolver(solicitud: UsuarioDto, aprobar: Boolean) {
        val id = solicitud.id ?: return
        if (_estado.value.procesando != null) return
        _estado.update { it.copy(procesando = id) }
        viewModelScope.launch {
            val aprobador = sesionRepository.usuarioActual()?.correo.orEmpty()
            val r = if (aprobar) usuarioRepository.aprobar(id, aprobador) else usuarioRepository.rechazar(id, aprobador)
            when (r) {
                is Resultado.Exito -> _estado.update { s ->
                    s.copy(
                        procesando = null,
                        solicitudes = s.solicitudes.filterNot { it.id == id },
                        mensaje = if (aprobar) "${solicitud.nombre} ya puede ingresar" else "Solicitud de ${solicitud.nombre} rechazada"
                    )
                }
                is Resultado.Error -> _estado.update { it.copy(procesando = null, mensaje = r.mensaje) }
            }
        }
    }

    fun mensajeMostrado() = _estado.update { it.copy(mensaje = null) }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as ServicioTecnicoApp
                SolicitudesCuentaViewModel(app.usuarioRepository, app.sesionRepository)
            }
        }
    }
}

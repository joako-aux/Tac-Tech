package cl.duoc.serviciotecnico.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.duoc.serviciotecnico.ServicioTecnicoApp
import cl.duoc.serviciotecnico.data.remote.Resultado
import cl.duoc.serviciotecnico.data.remote.dto.PerfilRequest
import cl.duoc.serviciotecnico.data.repository.CuentaRepository
import cl.duoc.serviciotecnico.data.repository.SesionRepository
import cl.duoc.serviciotecnico.domain.model.Rol
import cl.duoc.serviciotecnico.domain.validation.CampoCambioClave
import cl.duoc.serviciotecnico.domain.validation.ValidadorCambioClave
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CambiarClaveUiState(
    val nombre: String = "",
    val temporal: String = "",
    val nueva: String = "",
    val confirmacion: String = "",
    val guardando: Boolean = false,
    /** Rol con que se continua al panel una vez cambiada la clave. */
    val listoParaRol: Rol? = null,
    val mensaje: String? = null,
    val formulario: EstadoFormulario<CampoCambioClave> = EstadoFormulario()
) {
    fun error(campo: CampoCambioClave): String? = formulario.error(campo)
    fun valido(campo: CampoCambioClave): Boolean = formulario.correcto(campo)
}

/**
 * La clave que pone el administrador es temporal (el la conoce). Antes de usar la app el
 * usuario la reemplaza por una propia, que solo el sabe: asi se protege la integridad de la cuenta.
 */
class CambiarClaveTemporalViewModel(
    private val sesionRepository: SesionRepository,
    private val cuentaRepository: CuentaRepository
) : ViewModel() {

    private val _estado = MutableStateFlow(CambiarClaveUiState())
    val estado: StateFlow<CambiarClaveUiState> = _estado.asStateFlow()

    init {
        validar()
        viewModelScope.launch {
            val usuario = sesionRepository.usuarioActual()
            _estado.update { it.copy(nombre = usuario?.nombre.orEmpty()) }
        }
    }

    fun cambiarCampo(campo: CampoCambioClave, valor: String) {
        _estado.update {
            val s = when (campo) {
                CampoCambioClave.TEMPORAL -> it.copy(temporal = valor)
                CampoCambioClave.NUEVA -> it.copy(nueva = valor)
                CampoCambioClave.CONFIRMACION -> it.copy(confirmacion = valor)
            }
            s.copy(formulario = s.formulario.tocar(campo))
        }
        validar()
    }

    fun mensajeMostrado() = _estado.update { it.copy(mensaje = null) }

    private fun validar() {
        _estado.update {
            it.copy(formulario = it.formulario.conErrores(ValidadorCambioClave.validar(it.temporal, it.nueva, it.confirmacion)))
        }
    }

    fun guardar() {
        _estado.update { it.copy(formulario = it.formulario.enviar()) }
        val s = _estado.value
        if (s.guardando) return
        if (!s.formulario.esValido) {
            _estado.update { it.copy(mensaje = "Revisa los campos marcados en rojo") }
            return
        }
        _estado.update { it.copy(guardando = true) }
        viewModelScope.launch {
            val usuario = sesionRepository.usuarioActual()
            if (usuario == null) {
                _estado.update { it.copy(guardando = false, mensaje = "Tu sesion expiro; vuelve a ingresar") }
                return@launch
            }
            // Mismo endpoint que Mi perfil: exige la clave actual (la temporal) y deja la nueva
            val datos = PerfilRequest(usuario.correo, s.temporal, usuario.nombre, s.nueva, null, null)
            when (val r = cuentaRepository.actualizarPerfil(datos)) {
                is Resultado.Exito -> _estado.update { it.copy(guardando = false, listoParaRol = r.dato.rol) }
                is Resultado.Error -> _estado.update { it.copy(guardando = false, mensaje = r.mensaje) }
            }
        }
    }

    fun cerrarSesion(onCerrada: () -> Unit) {
        viewModelScope.launch {
            sesionRepository.cerrarSesion()
            onCerrada()
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as ServicioTecnicoApp
                CambiarClaveTemporalViewModel(app.sesionRepository, app.cuentaRepository)
            }
        }
    }
}

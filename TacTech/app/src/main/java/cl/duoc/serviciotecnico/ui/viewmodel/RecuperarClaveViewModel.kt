package cl.duoc.serviciotecnico.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.duoc.serviciotecnico.ServicioTecnicoApp
import cl.duoc.serviciotecnico.data.remote.Resultado
import cl.duoc.serviciotecnico.data.repository.CuentaRepository
import cl.duoc.serviciotecnico.domain.validation.CampoRecuperar
import cl.duoc.serviciotecnico.domain.validation.ValidadorRecuperar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RecuperarClaveUiState(
    val correo: String = "",
    /** null = paso 1 (escribir el correo). Con texto = paso 2 (responder y elegir la nueva clave). */
    val pregunta: String? = null,
    val respuesta: String = "",
    val clave: String = "",
    val confirmacion: String = "",
    val procesando: Boolean = false,
    /** true cuando la contraseña se cambio: la pantalla vuelve al login. */
    val recuperada: Boolean = false,
    val mensaje: String? = null,
    val formulario: EstadoFormulario<CampoRecuperar> = EstadoFormulario()
) {
    val enPasoDos: Boolean get() = pregunta != null
    fun error(campo: CampoRecuperar): String? = formulario.error(campo)
    fun valido(campo: CampoRecuperar): Boolean = formulario.correcto(campo)
}

/**
 * Recuperar la contraseña sin servicio de correo, en dos pasos:
 * 1. El usuario escribe su correo y la app muestra su pregunta de seguridad.
 * 2. Si la respuesta coincide (el backend la compara con su hash BCrypt), define una clave nueva.
 */
class RecuperarClaveViewModel(private val cuentaRepository: CuentaRepository) : ViewModel() {

    private val _estado = MutableStateFlow(RecuperarClaveUiState())
    val estado: StateFlow<RecuperarClaveUiState> = _estado.asStateFlow()

    init {
        validar()
    }

    fun cambiarCampo(campo: CampoRecuperar, valor: String) {
        _estado.update {
            val s = when (campo) {
                // Cambiar el correo vuelve al paso 1: la pregunta era de otra cuenta
                CampoRecuperar.CORREO -> it.copy(correo = valor.trim(), pregunta = null)
                CampoRecuperar.RESPUESTA -> it.copy(respuesta = valor)
                CampoRecuperar.CLAVE -> it.copy(clave = valor)
                CampoRecuperar.CONFIRMACION -> it.copy(confirmacion = valor)
            }
            s.copy(formulario = s.formulario.tocar(campo))
        }
        validar()
    }

    fun mensajeMostrado() = _estado.update { it.copy(mensaje = null) }

    private fun validar() {
        _estado.update {
            val errores = if (it.enPasoDos) ValidadorRecuperar.validar(it.correo, it.respuesta, it.clave, it.confirmacion)
            else ValidadorRecuperar.validarCorreo(it.correo)
            it.copy(formulario = it.formulario.conErrores(errores))
        }
    }

    /** Paso 1: trae la pregunta de seguridad de la cuenta. */
    fun buscarPregunta() {
        _estado.update { it.copy(formulario = it.formulario.enviar()) }
        val s = _estado.value
        if (s.procesando) return
        if (!s.formulario.esValido) {
            _estado.update { it.copy(mensaje = "Escribe un correo valido") }
            return
        }
        _estado.update { it.copy(procesando = true) }
        viewModelScope.launch {
            when (val r = cuentaRepository.preguntaDe(s.correo)) {
                // Paso 2: la pregunta aparece y los campos nuevos parten sin errores visibles
                is Resultado.Exito -> _estado.update {
                    it.copy(procesando = false, pregunta = r.dato, formulario = EstadoFormulario())
                }
                is Resultado.Error -> _estado.update { it.copy(procesando = false, mensaje = r.mensaje) }
            }
            validar()
        }
    }

    /** Paso 2: envia la respuesta y la nueva contraseña. */
    fun recuperar() {
        _estado.update { it.copy(formulario = it.formulario.enviar()) }
        val s = _estado.value
        if (s.procesando) return
        if (!s.formulario.esValido) {
            _estado.update { it.copy(mensaje = "Revisa los campos marcados en rojo") }
            return
        }
        _estado.update { it.copy(procesando = true) }
        viewModelScope.launch {
            when (val r = cuentaRepository.recuperarClave(s.correo, s.respuesta.trim(), s.clave)) {
                is Resultado.Exito -> _estado.update { it.copy(procesando = false, recuperada = true) }
                is Resultado.Error -> _estado.update { it.copy(procesando = false, mensaje = r.mensaje) }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as ServicioTecnicoApp
                RecuperarClaveViewModel(app.cuentaRepository)
            }
        }
    }
}

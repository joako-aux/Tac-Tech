package cl.duoc.serviciotecnico.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.duoc.serviciotecnico.ServicioTecnicoApp
import cl.duoc.serviciotecnico.data.remote.Resultado
import cl.duoc.serviciotecnico.data.remote.dto.EmpresaDto
import cl.duoc.serviciotecnico.data.remote.dto.RegistroRequest
import cl.duoc.serviciotecnico.data.repository.CuentaRepository
import cl.duoc.serviciotecnico.data.repository.EmpresaRepository
import cl.duoc.serviciotecnico.domain.model.PreguntasSeguridad
import cl.duoc.serviciotecnico.domain.model.Rol
import cl.duoc.serviciotecnico.domain.validation.CampoRegistro
import cl.duoc.serviciotecnico.domain.validation.DatosRegistro
import cl.duoc.serviciotecnico.domain.validation.ValidadorRegistro
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RegistroUiState(
    val nombre: String = "",
    val correo: String = "",
    val clave: String = "",
    val confirmacion: String = "",
    val rol: Rol = Rol.CLIENTE,
    val empresaId: Long? = null,
    val pregunta: String = "",
    val respuesta: String = "",
    val empresas: List<EmpresaDto> = emptyList(),
    val errorEmpresas: String? = null,
    val enviando: Boolean = false,
    /** Correo de la solicitud enviada: la pantalla vuelve al login con un aviso. */
    val enviada: String? = null,
    val mensaje: String? = null,
    val formulario: EstadoFormulario<CampoRegistro> = EstadoFormulario()
) {
    val empresa: EmpresaDto? get() = empresas.firstOrNull { it.id == empresaId }
    val pideEmpresa: Boolean get() = rol == Rol.CLIENTE
    val preguntas: List<String> get() = PreguntasSeguridad.opciones
    fun error(campo: CampoRegistro): String? = formulario.error(campo)
    fun valido(campo: CampoRegistro): Boolean = formulario.correcto(campo)
    fun datos() = DatosRegistro(nombre, correo, clave, confirmacion, rol, empresaId, pregunta, respuesta)
}

/**
 * Solicitar una cuenta desde el inicio de sesion. Cualquier rol puede pedirla, pero la cuenta
 * queda PENDIENTE: solo entra cuando un administrador con permiso la aprueba.
 */
class RegistroViewModel(
    private val cuentaRepository: CuentaRepository,
    private val empresaRepository: EmpresaRepository
) : ViewModel() {

    private val _estado = MutableStateFlow(RegistroUiState())
    val estado: StateFlow<RegistroUiState> = _estado.asStateFlow()

    init {
        validar()
        cargarEmpresas()
    }

    /** Las empresas registradas (para los clientes). Sin conexion se puede reintentar. */
    fun cargarEmpresas() {
        _estado.update { it.copy(errorEmpresas = null) }
        viewModelScope.launch {
            when (val r = empresaRepository.listar()) {
                is Resultado.Exito -> _estado.update { it.copy(empresas = r.dato) }
                is Resultado.Error -> _estado.update { it.copy(errorEmpresas = r.mensaje) }
            }
        }
    }

    fun cambiarCampo(campo: CampoRegistro, valor: String) {
        _estado.update {
            val s = when (campo) {
                CampoRegistro.NOMBRE -> it.copy(nombre = valor)
                CampoRegistro.CORREO -> it.copy(correo = valor.trim())
                CampoRegistro.CLAVE -> it.copy(clave = valor)
                CampoRegistro.CONFIRMACION -> it.copy(confirmacion = valor)
                CampoRegistro.RESPUESTA -> it.copy(respuesta = valor)
                CampoRegistro.EMPRESA, CampoRegistro.PREGUNTA -> it // se eligen de una lista
            }
            s.copy(formulario = s.formulario.tocar(campo))
        }
        validar()
    }

    fun cambiarRol(rol: Rol) {
        // Solo los clientes tienen empresa
        _estado.update { it.copy(rol = rol, empresaId = if (rol == Rol.CLIENTE) it.empresaId else null) }
        validar()
    }

    fun cambiarEmpresa(empresa: EmpresaDto) {
        _estado.update { it.copy(empresaId = empresa.id, formulario = it.formulario.tocar(CampoRegistro.EMPRESA)) }
        validar()
    }

    fun cambiarPregunta(pregunta: String) {
        _estado.update { it.copy(pregunta = pregunta, formulario = it.formulario.tocar(CampoRegistro.PREGUNTA)) }
        validar()
    }

    fun mensajeMostrado() = _estado.update { it.copy(mensaje = null) }

    private fun validar() {
        _estado.update { it.copy(formulario = it.formulario.conErrores(ValidadorRegistro.validar(it.datos()))) }
    }

    fun enviar() {
        _estado.update { it.copy(formulario = it.formulario.enviar()) }
        val s = _estado.value
        if (s.enviando) return
        if (!s.formulario.esValido) {
            _estado.update { it.copy(mensaje = "Revisa los campos marcados en rojo") }
            return
        }
        _estado.update { it.copy(enviando = true) }
        viewModelScope.launch {
            val datos = RegistroRequest(
                nombre = s.nombre.trim(),
                correo = s.correo.lowercase(),
                clave = s.clave,
                rol = s.rol.name,
                empresaId = s.empresaId,
                preguntaSeguridad = s.pregunta,
                respuestaSeguridad = s.respuesta.trim()
            )
            when (val r = cuentaRepository.registrar(datos)) {
                is Resultado.Exito -> _estado.update { it.copy(enviando = false, enviada = r.dato.correo) }
                is Resultado.Error -> _estado.update { it.copy(enviando = false, mensaje = r.mensaje) }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as ServicioTecnicoApp
                RegistroViewModel(app.cuentaRepository, app.empresaRepository)
            }
        }
    }
}

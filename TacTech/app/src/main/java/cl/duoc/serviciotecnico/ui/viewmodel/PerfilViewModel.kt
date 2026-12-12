package cl.duoc.serviciotecnico.ui.viewmodel

import cl.duoc.serviciotecnico.BuildConfig
import java.net.URLEncoder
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
import cl.duoc.serviciotecnico.domain.model.PreguntasSeguridad
import cl.duoc.serviciotecnico.domain.model.Usuario
import cl.duoc.serviciotecnico.domain.validation.CampoPerfil
import cl.duoc.serviciotecnico.domain.validation.DatosPerfil
import cl.duoc.serviciotecnico.domain.validation.ValidadorPerfil
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PerfilUiState(
    val usuario: Usuario? = null,
    val nombre: String = "",
    val claveActual: String = "",
    val claveNueva: String = "",
    val confirmacion: String = "",
    /** Pregunta que la cuenta tiene hoy en el servidor (null si aun no define una). */
    val preguntaActual: String? = null,
    /** Pregunta nueva elegida; null = mantener la actual. */
    val preguntaNueva: String? = null,
    val respuesta: String = "",
    val guardando: Boolean = false,
    val guardado: Boolean = false,
    /** Subiendo o quitando la foto de perfil. */
    val subiendoFoto: Boolean = false,
    val mensaje: String? = null,
    val formulario: EstadoFormulario<CampoPerfil> = EstadoFormulario()
) {
    /** Direccion de la foto en el backend; cambia con cada foto nueva para que no quede la antigua en cache. */
    val urlFoto: String?
        get() = usuario?.takeIf { it.fotoActualizada != null }?.let { urlFotoPerfil(it.correo, it.fotoActualizada) }

    /** Iniciales para el avatar cuando no hay foto. */
    val iniciales: String
        get() = nombre.trim().split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }

    fun error(campo: CampoPerfil): String? = formulario.error(campo)
    fun valido(campo: CampoPerfil): Boolean = formulario.correcto(campo)

    /** Opciones del selector: las predefinidas mas la actual, si es otra. */
    val preguntas: List<String>
        get() = (listOfNotNull(preguntaActual) + PreguntasSeguridad.opciones).distinct()

    fun datos() = DatosPerfil(nombre, claveActual, claveNueva, confirmacion, preguntaNueva != null, respuesta)
}

/**
 * "Mi perfil", igual para los 4 roles: foto, nombre, contraseña y pregunta de seguridad.
 * El correo no se edita porque es el usuario de ingreso. La foto no requiere aprobacion
 * (es del propio usuario) y se guarda en el servidor. Requiere conexion.
 */
class PerfilViewModel(
    private val sesionRepository: SesionRepository,
    private val cuentaRepository: CuentaRepository
) : ViewModel() {

    private val _estado = MutableStateFlow(PerfilUiState())
    val estado: StateFlow<PerfilUiState> = _estado.asStateFlow()

    init {
        validar()
        viewModelScope.launch {
            val usuario = sesionRepository.usuarioActual()
            _estado.update { it.copy(usuario = usuario, nombre = usuario?.nombre.orEmpty()) }
            validar()
            if (usuario != null) {
                val pregunta = cuentaRepository.preguntaActual(usuario.correo)
                _estado.update { it.copy(preguntaActual = pregunta) }
            }
        }
    }

    fun cambiarCampo(campo: CampoPerfil, valor: String) {
        _estado.update {
            val s = when (campo) {
                CampoPerfil.NOMBRE -> it.copy(nombre = valor)
                CampoPerfil.CLAVE_ACTUAL -> it.copy(claveActual = valor)
                CampoPerfil.CLAVE_NUEVA -> it.copy(claveNueva = valor)
                CampoPerfil.CONFIRMACION -> it.copy(confirmacion = valor)
                CampoPerfil.RESPUESTA -> it.copy(respuesta = valor)
            }
            s.copy(formulario = s.formulario.tocar(campo))
        }
        validar()
    }

    /** Al elegir una pregunta (aunque sea la misma de antes) se pide escribir su respuesta. */
    fun cambiarPregunta(pregunta: String) {
        _estado.update { it.copy(preguntaNueva = pregunta) }
        validar()
    }

    fun mensajeMostrado() = _estado.update { it.copy(mensaje = null) }

    private fun validar() {
        _estado.update { it.copy(formulario = it.formulario.conErrores(ValidadorPerfil.validar(it.datos()))) }
    }

    fun guardar() {
        _estado.update { it.copy(formulario = it.formulario.enviar()) }
        val s = _estado.value
        if (s.guardando) return
        val usuario = s.usuario
        if (!s.formulario.esValido || usuario == null) {
            _estado.update { it.copy(mensaje = "Revisa los campos marcados en rojo") }
            return
        }
        _estado.update { it.copy(guardando = true) }
        viewModelScope.launch {
            val datos = PerfilRequest(
                correo = usuario.correo,
                claveActual = s.claveActual,
                nombre = s.nombre.trim(),
                claveNueva = s.claveNueva.ifEmpty { null },
                preguntaSeguridad = s.preguntaNueva,
                respuestaSeguridad = s.preguntaNueva?.let { s.respuesta.trim() }
            )
            when (val r = cuentaRepository.actualizarPerfil(datos)) {
                is Resultado.Exito -> _estado.update { it.copy(guardando = false, guardado = true, usuario = r.dato) }
                is Resultado.Error -> _estado.update { it.copy(guardando = false, mensaje = r.mensaje) }
            }
        }
    }

    /** [jpeg] ya viene reducido y comprimido (ver FotoPerfil.comprimir). */
    fun subirFoto(jpeg: ByteArray?) {
        val usuario = _estado.value.usuario ?: return
        if (jpeg == null) {
            _estado.update { it.copy(mensaje = "No se pudo leer la imagen") }
            return
        }
        cambiarFoto { cuentaRepository.cambiarFoto(usuario.correo, jpeg) }
    }

    fun quitarFoto() {
        val usuario = _estado.value.usuario ?: return
        cambiarFoto { cuentaRepository.quitarFoto(usuario.correo) }
    }

    private fun cambiarFoto(accion: suspend () -> Resultado<Usuario>) {
        if (_estado.value.subiendoFoto) return
        _estado.update { it.copy(subiendoFoto = true) }
        viewModelScope.launch {
            when (val r = accion()) {
                is Resultado.Exito -> _estado.update {
                    it.copy(subiendoFoto = false, usuario = r.dato, mensaje = "Foto de perfil actualizada")
                }
                is Resultado.Error -> _estado.update { it.copy(subiendoFoto = false, mensaje = r.mensaje) }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as ServicioTecnicoApp
                PerfilViewModel(app.sesionRepository, app.cuentaRepository)
            }
        }
    }
}

/** URL de la foto de perfil en tactech-backend; [version] evita que Coil muestre la foto anterior. */
fun urlFotoPerfil(correo: String, version: String?): String =
    "${BuildConfig.API_URL}api/usuarios/foto?correo=${URLEncoder.encode(correo, "UTF-8")}" +
        "&v=${URLEncoder.encode(version.orEmpty(), "UTF-8")}"

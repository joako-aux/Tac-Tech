package cl.duoc.serviciotecnico.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.duoc.serviciotecnico.ServicioTecnicoApp
import cl.duoc.serviciotecnico.data.remote.Resultado
import cl.duoc.serviciotecnico.data.remote.dto.EmpresaDto
import cl.duoc.serviciotecnico.data.remote.dto.UsuarioRequest
import cl.duoc.serviciotecnico.data.repository.EmpresaRepository
import cl.duoc.serviciotecnico.data.repository.SesionRepository
import cl.duoc.serviciotecnico.data.repository.UsuarioRepository
import cl.duoc.serviciotecnico.domain.model.PreguntasSeguridad
import cl.duoc.serviciotecnico.domain.model.Rol
import cl.duoc.serviciotecnico.domain.validation.CampoUsuario
import cl.duoc.serviciotecnico.domain.validation.ValidadorUsuario
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FormularioUsuarioUiState(
    val esNuevo: Boolean = true,
    val nombre: String = "",
    val correo: String = "",
    val clave: String = "",
    val rol: Rol = Rol.TECNICO,
    val activo: Boolean = true,
    val empresaId: Long? = null,
    /** Pregunta que ya tiene el usuario (solo al editar). */
    val preguntaActual: String? = null,
    /** Pregunta elegida en el formulario ("" = no cambiarla al editar). */
    val pregunta: String = "",
    val respuesta: String = "",
    /** Permiso de aprobar solicitudes de cuenta (solo administradores). */
    val puedeAprobar: Boolean = false,
    /** El usuario editado es el administrador principal: no se desactiva ni cambia de rol. */
    val esPrincipal: Boolean = false,
    /** Quien edita es el administrador principal: solo el puede otorgar el permiso de aprobar. */
    val editorEsPrincipal: Boolean = false,
    /** Correo de quien edita (viaja como "otorgadoPor"). */
    val editor: String? = null,
    val empresas: List<EmpresaDto> = emptyList(),
    val cargando: Boolean = false,
    val guardando: Boolean = false,
    val guardado: Boolean = false,
    val mensaje: String? = null,
    val formulario: EstadoFormulario<CampoUsuario> = EstadoFormulario()
) {
    fun error(campo: CampoUsuario): String? = formulario.error(campo)
    fun valido(campo: CampoUsuario): Boolean = formulario.correcto(campo)
    val empresa: EmpresaDto? get() = empresas.firstOrNull { it.id == empresaId }
    val pideEmpresa: Boolean get() = rol == Rol.CLIENTE

    /** Al crear siempre se pide; al editar solo si se elige una pregunta nueva. */
    val pideRespuesta: Boolean get() = esNuevo || pregunta.isNotBlank()

    /** Preguntas para elegir: la actual (si no es una de las predefinidas) + las predefinidas. */
    val preguntas: List<String> get() = (listOfNotNull(preguntaActual) + PreguntasSeguridad.opciones).distinct()

    /** El interruptor "Puede aprobar usuarios" solo lo ve el principal, para otros administradores. */
    val muestraPermisoAprobar: Boolean get() = editorEsPrincipal && rol == Rol.ADMINISTRADOR && !esPrincipal
}

/**
 * Crear o editar un usuario de cualquiera de los 4 roles (incluye dar de alta inspectores).
 * Al crear exige pregunta y respuesta de seguridad. La clave que escribe el administrador es
 * TEMPORAL: el usuario debe reemplazarla al ingresar (el administrador nunca conoce la definitiva).
 */
class FormularioUsuarioViewModel(
    private val usuarioId: Long?,
    private val usuarioRepository: UsuarioRepository,
    private val empresaRepository: EmpresaRepository,
    /** Para saber quien edita (principal o no). Opcional para no exigirlo en todas las pruebas. */
    private val sesionRepository: SesionRepository? = null
) : ViewModel() {

    private val _estado = MutableStateFlow(FormularioUsuarioUiState(esNuevo = usuarioId == null))
    val estado: StateFlow<FormularioUsuarioUiState> = _estado.asStateFlow()

    init {
        validar()
        cargar()
    }

    private fun cargar() {
        _estado.update { it.copy(cargando = true) }
        viewModelScope.launch {
            val editor = sesionRepository?.usuarioActual()
            _estado.update { it.copy(editor = editor?.correo, editorEsPrincipal = editor?.principal == true) }
            when (val r = empresaRepository.listar()) {
                is Resultado.Exito -> _estado.update { it.copy(empresas = r.dato) }
                is Resultado.Error -> _estado.update { it.copy(mensaje = r.mensaje) }
            }
            if (usuarioId != null) {
                when (val r = usuarioRepository.listar()) {
                    is Resultado.Exito -> r.dato.firstOrNull { it.id == usuarioId }?.let { u ->
                        _estado.update {
                            it.copy(
                                nombre = u.nombre,
                                correo = u.correo,
                                rol = Rol.valueOf(u.rol),
                                activo = u.activo,
                                empresaId = u.empresaId,
                                preguntaActual = u.preguntaSeguridad,
                                puedeAprobar = u.puedeAprobar,
                                esPrincipal = u.principal
                            )
                        }
                    }
                    is Resultado.Error -> _estado.update { it.copy(mensaje = r.mensaje) }
                }
            }
            _estado.update { it.copy(cargando = false) }
            validar()
        }
    }

    fun cambiarCampo(campo: CampoUsuario, valor: String) {
        _estado.update {
            val s = when (campo) {
                CampoUsuario.NOMBRE -> it.copy(nombre = valor)
                CampoUsuario.CORREO -> it.copy(correo = valor.trim())
                CampoUsuario.CLAVE -> it.copy(clave = valor)
                CampoUsuario.RESPUESTA -> it.copy(respuesta = valor)
                CampoUsuario.EMPRESA, CampoUsuario.PREGUNTA -> it // se eligen de una lista
            }
            s.copy(formulario = s.formulario.tocar(campo))
        }
        validar()
    }

    fun cambiarRol(rol: Rol) {
        // El principal siempre es administrador
        if (_estado.value.esPrincipal) return
        _estado.update { it.copy(rol = rol, empresaId = if (rol == Rol.CLIENTE) it.empresaId else null) }
        validar()
    }

    fun cambiarEmpresa(empresa: EmpresaDto) {
        _estado.update { it.copy(empresaId = empresa.id, formulario = it.formulario.tocar(CampoUsuario.EMPRESA)) }
        validar()
    }

    fun cambiarPregunta(pregunta: String) {
        _estado.update { it.copy(pregunta = pregunta, formulario = it.formulario.tocar(CampoUsuario.PREGUNTA)) }
        validar()
    }

    fun cambiarActivo(activo: Boolean) {
        // El principal no se puede desactivar
        if (_estado.value.esPrincipal) return
        _estado.update { it.copy(activo = activo) }
    }

    fun cambiarPuedeAprobar(valor: Boolean) = _estado.update { it.copy(puedeAprobar = valor) }

    fun mensajeMostrado() = _estado.update { it.copy(mensaje = null) }

    private fun validar() {
        _estado.update {
            it.copy(
                formulario = it.formulario.conErrores(
                    ValidadorUsuario.validar(
                        it.nombre, it.correo, it.clave, it.rol, it.empresaId, it.esNuevo, it.pregunta, it.respuesta
                    )
                )
            )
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
            val datos = UsuarioRequest(
                nombre = s.nombre.trim(),
                correo = s.correo.trim().lowercase(),
                clave = s.clave.ifEmpty { null },
                rol = s.rol.name,
                activo = s.activo,
                empresaId = s.empresaId,
                preguntaSeguridad = s.pregunta.ifBlank { null },
                respuestaSeguridad = if (s.pregunta.isBlank()) null else s.respuesta.trim(),
                // Solo el principal manda el permiso; para el resto queda como esta
                puedeAprobar = if (s.muestraPermisoAprobar) s.puedeAprobar else null,
                otorgadoPor = if (s.muestraPermisoAprobar) s.editor else null
            )
            when (val r = usuarioRepository.guardar(usuarioId, datos)) {
                is Resultado.Exito -> _estado.update { it.copy(guardando = false, guardado = true) }
                is Resultado.Error -> _estado.update { it.copy(guardando = false, mensaje = r.mensaje) }
            }
        }
    }

    companion object {
        fun factory(usuarioId: Long?): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as ServicioTecnicoApp
                FormularioUsuarioViewModel(usuarioId, app.usuarioRepository, app.empresaRepository, app.sesionRepository)
            }
        }
    }
}

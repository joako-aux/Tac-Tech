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
import cl.duoc.serviciotecnico.data.repository.ResultadoDeVisita
import cl.duoc.serviciotecnico.data.repository.SesionRepository
import cl.duoc.serviciotecnico.data.repository.TicketRepository
import cl.duoc.serviciotecnico.domain.model.Distancia
import cl.duoc.serviciotecnico.domain.model.ResultadoInspeccion
import cl.duoc.serviciotecnico.domain.validation.CampoInspeccion
import cl.duoc.serviciotecnico.domain.validation.DatosInspeccion
import cl.duoc.serviciotecnico.domain.validation.ValidadorInspeccion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FormularioInspeccionUiState(
    val cargando: Boolean = true,
    /** true si no existe el reporte o el encargo pedido. */
    val noEncontrado: Boolean = false,
    /** Encargo del administrador que se esta atendiendo (null = inspeccion libre). */
    val encargo: Inspeccion? = null,
    /** Reporte del tecnico contra el que se compara la ubicacion. */
    val guia: Guia? = null,
    val ticket: Ticket? = null,
    val resultado: ResultadoInspeccion? = null,
    val comentario: String = "",
    val fotoUri: String? = null,
    /** Ubicacion actual del inspector. */
    val latitud: Double? = null,
    val longitud: Double? = null,
    val guardando: Boolean = false,
    val guardado: Boolean = false,
    val mensaje: String? = null,
    val formulario: EstadoFormulario<CampoInspeccion> = EstadoFormulario()
) {
    val tieneUbicacion: Boolean get() = latitud != null && longitud != null

    /** El reporte del tecnico tiene coordenadas con las que comparar. */
    val reporteConUbicacion: Boolean get() = guia?.latitud != null && guia.longitud != null

    /**
     * Metros entre donde esta el inspector y donde el tecnico tomo la foto del reporte.
     * null mientras falte alguna de las dos ubicaciones.
     */
    val distanciaMetros: Double?
        get() {
            val g = guia ?: return null
            val latReporte = g.latitud ?: return null
            val lonReporte = g.longitud ?: return null
            val latInspector = latitud ?: return null
            val lonInspector = longitud ?: return null
            return Distancia.metrosEntre(latReporte, lonReporte, latInspector, lonInspector)
        }

    fun error(campo: CampoInspeccion): String? = formulario.error(campo)
    fun valido(campo: CampoInspeccion): Boolean = formulario.correcto(campo)

    fun datos() = DatosInspeccion(resultado, comentario, fotoUri != null, tieneUbicacion)
}

/**
 * Inspeccion en terreno. Se abre desde un ticket elegido libremente ([ticketId]) o desde
 * un encargo del administrador ([encargoId]). En ambos casos se compara con el ultimo reporte
 * del tecnico que tenga GPS; si el tecnico aun no emite reporte, se guarda sin distancia.
 *
 * Evidencia obligatoria: la ubicacion actual del inspector (GPS) y una foto (camara).
 * Se guarda en el telefono y se sincroniza con el backend al haber conexion.
 */
class FormularioInspeccionViewModel(
    private val ticketId: String?,
    private val encargoId: String?,
    private val guiaRepository: GuiaRepository,
    private val ticketRepository: TicketRepository,
    private val inspeccionRepository: InspeccionRepository,
    private val sesionRepository: SesionRepository
) : ViewModel() {

    private val _estado = MutableStateFlow(FormularioInspeccionUiState())
    val estado: StateFlow<FormularioInspeccionUiState> = _estado.asStateFlow()

    init {
        validar()
        viewModelScope.launch { cargar() }
    }

    private suspend fun cargar() {
        val encargo = encargoId?.let { inspeccionRepository.obtener(it) }
        val idTicket = encargo?.ticketId ?: ticketId
        val ticket = idTicket?.let { ticketRepository.obtenerTicket(it) }
        val guia = idTicket?.let { guiaRepository.ultimaConUbicacion(it) }
        _estado.update {
            it.copy(
                cargando = false,
                noEncontrado = encargo == null && ticket == null,
                encargo = encargo,
                guia = guia,
                ticket = ticket
            )
        }
    }

    fun cambiarResultado(resultado: ResultadoInspeccion) {
        _estado.update { it.copy(resultado = resultado, formulario = it.formulario.tocar(CampoInspeccion.RESULTADO)) }
        validar()
    }

    fun cambiarComentario(valor: String) {
        _estado.update { it.copy(comentario = valor, formulario = it.formulario.tocar(CampoInspeccion.COMENTARIO)) }
        validar()
    }

    /**
     * Evidencia del inspector: la foto y su ubicacion obtenida en el mismo instante.
     * La distancia al punto del tecnico se recalcula en el estado ([FormularioInspeccionUiState.distanciaMetros]).
     */
    fun agregarEvidencia(uri: String, latitud: Double, longitud: Double) {
        tomarFoto(uri)
        registrarUbicacion(latitud, longitud)
        _estado.update { it.copy(mensaje = "Foto y ubicacion GPS registradas") }
    }

    /** Ubicacion actual del inspector. La llama [agregarEvidencia] al tomar la foto. */
    fun registrarUbicacion(latitud: Double, longitud: Double) {
        _estado.update {
            it.copy(
                latitud = latitud,
                longitud = longitud,
                mensaje = "Ubicacion registrada",
                formulario = it.formulario.tocar(CampoInspeccion.UBICACION)
            )
        }
        validar()
    }

    /** Recurso nativo camara: una foto como evidencia de la visita (la nueva reemplaza a la anterior). */
    fun tomarFoto(uri: String) {
        _estado.update { it.copy(fotoUri = uri, formulario = it.formulario.tocar(CampoInspeccion.FOTO)) }
        validar()
    }

    fun quitarFoto() {
        _estado.update { it.copy(fotoUri = null, formulario = it.formulario.tocar(CampoInspeccion.FOTO)) }
        validar()
    }

    fun mensajeMostrado() = _estado.update { it.copy(mensaje = null) }

    private fun validar() {
        _estado.update { it.copy(formulario = it.formulario.conErrores(ValidadorInspeccion.validar(it.datos()))) }
    }

    fun guardar() {
        _estado.update { it.copy(formulario = it.formulario.enviar()) }
        val s = _estado.value
        if (s.guardando) return
        val ticketId = s.encargo?.ticketId ?: s.ticket?.id
        val foto = s.fotoUri
        val lat = s.latitud
        val lon = s.longitud
        val resultado = s.resultado
        if (!s.formulario.esValido || ticketId == null || foto == null || lat == null || lon == null || resultado == null) {
            val falta = s.formulario.errores.keys
            val texto = when {
                CampoInspeccion.FOTO in falta && CampoInspeccion.UBICACION in falta -> "Falta la foto y tu ubicacion actual"
                CampoInspeccion.FOTO in falta -> "Falta la fotografia de la visita"
                CampoInspeccion.UBICACION in falta -> "Falta registrar tu ubicacion actual"
                else -> "Revisa los campos marcados en rojo"
            }
            _estado.update { it.copy(mensaje = texto) }
            return
        }
        _estado.update { it.copy(guardando = true) }
        viewModelScope.launch {
            val usuario = sesionRepository.usuarioActual()
            if (usuario == null) {
                _estado.update { it.copy(guardando = false, mensaje = "Tu sesion expiro; vuelve a ingresar") }
                return@launch
            }
            // Una sola inspeccion por ticket: si no es su encargo y alguien ya lo inspecciono, no se repite
            if (s.encargo == null && inspeccionRepository.observarPorTicket(ticketId).first().isNotEmpty()) {
                _estado.update { it.copy(guardando = false, mensaje = "Este ticket ya tiene una inspeccion") }
                return@launch
            }
            inspeccionRepository.registrar(
                encargoId = s.encargo?.id,
                ticketId = ticketId,
                guiaId = s.guia?.id,
                inspectorCorreo = usuario.correo,
                inspectorNombre = usuario.nombre,
                visita = ResultadoDeVisita(resultado, s.comentario, foto, lat, lon, s.distanciaMetros)
            )
            _estado.update { it.copy(guardando = false, guardado = true) }
        }
    }

    companion object {
        fun factory(ticketId: String?, encargoId: String?): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as ServicioTecnicoApp
                FormularioInspeccionViewModel(
                    ticketId, encargoId,
                    app.guiaRepository, app.ticketRepository, app.inspeccionRepository, app.sesionRepository
                )
            }
        }
    }
}

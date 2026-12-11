package cl.duoc.serviciotecnico.data.remote.dto

/*
 * Objetos que viajan por HTTP entre la app y tactech-backend (JSON con Gson).
 * Son distintos de las entidades de Room: la red no necesita saber de pendienteSync
 * y las fechas viajan como texto ISO-8601 (ej: 2026-11-02T16:45:00).
 * Los enum viajan por su nombre (ABIERTO, ALTA, ARRENDADO, TECNICO...).
 */

data class LoginRequest(
    val correo: String,
    val clave: String
)

data class UsuarioDto(
    val id: Long? = null,
    val nombre: String,
    val correo: String,
    val rol: String,
    val activo: Boolean = true,
    val empresaId: Long? = null,
    val empresaNombre: String? = null,
    /** Pregunta de seguridad del usuario (nunca viaja la respuesta). */
    val preguntaSeguridad: String? = null,
    /** PENDIENTE (registro sin aprobar) o ACTIVA. */
    val estadoCuenta: String? = null,
    val principal: Boolean = false,
    val puedeAprobar: Boolean = false,
    val claveTemporal: Boolean = false,
    val fotoActualizada: String? = null
) {
    val pendiente: Boolean get() = estadoCuenta == "PENDIENTE"
}

/** Registro publico: cualquier rol, queda pendiente hasta que un administrador lo apruebe. */
data class RegistroRequest(
    val nombre: String,
    val correo: String,
    val clave: String,
    val rol: String,
    val empresaId: Long?,
    val preguntaSeguridad: String,
    val respuestaSeguridad: String
)

/** Imagen de una evidencia (foto de reporte o de inspeccion) en JPEG codificada en Base64. */
data class ImagenRequest(val imagenBase64: String)

/** Foto de perfil en JPEG codificada en Base64. */
data class FotoPerfilRequest(val correo: String, val fotoBase64: String)

/** Recuperar contraseña, paso 1. */
data class CorreoRequest(val correo: String)

data class PreguntaDto(val pregunta: String)

/** Recuperar contraseña, paso 2. */
data class RecuperarClaveRequest(
    val correo: String,
    val respuesta: String,
    val claveNueva: String
)

/** Mi perfil: siempre con la clave actual. claveNueva o pregunta null = no cambiarlas. */
data class PerfilRequest(
    val correo: String,
    val claveActual: String,
    val nombre: String,
    val claveNueva: String?,
    val preguntaSeguridad: String?,
    val respuestaSeguridad: String?
)

/** Crear o editar un usuario (administrador). clave vacia al editar = no cambiarla. */
data class UsuarioRequest(
    val nombre: String,
    val correo: String,
    val clave: String?,
    val rol: String,
    val activo: Boolean,
    val empresaId: Long?,
    /** Obligatorias al crear (cualquier rol). Al editar, null = mantener la pregunta actual. */
    val preguntaSeguridad: String? = null,
    val respuestaSeguridad: String? = null,
    /** Permiso de aprobar registros (solo administradores; null = no cambiarlo). */
    val puedeAprobar: Boolean? = null,
    /** Quien otorga el permiso: el backend exige que sea el administrador principal. */
    val otorgadoPor: String? = null
)

data class EmpresaDto(
    val id: Long? = null,
    val nombre: String,
    val rut: String,
    val direccion: String,
    val telefono: String?
)

data class SolicitudDto(
    val id: String,
    val clienteCorreo: String,
    val clienteNombre: String?,
    val empresaNombre: String?,
    val titulo: String,
    val descripcion: String,
    val direccion: String,
    val equipoNombre: String,
    val equipoModelo: String,
    val equipoSerie: String,
    val propiedad: String,
    val estado: String,
    val motivo: String?,
    val ticketId: String?,
    val fechaCreacion: String,
    val fechaActualizacion: String
)

data class ConfirmarSolicitudRequest(
    val tecnicoCorreo: String,
    val prioridad: String
)

data class MotivoRequest(val motivo: String)

/** Cuerpo de error que devuelve tactech-backend (GlobalExceptionHandler). */
data class ErrorDto(
    val estado: Int?,
    val mensaje: String?,
    val errores: Map<String, String>?
)

data class EquipoDto(
    val id: String,
    val nombre: String,
    val modelo: String,
    val serie: String,
    val propiedad: String
)

data class TicketDto(
    val id: String,
    val numero: Int,
    val titulo: String,
    val descripcion: String,
    val cliente: String,
    val direccion: String,
    val prioridad: String,
    val estado: String,
    val equipoId: String,
    val tecnicoCorreo: String?,
    val fechaCreacion: String,
    val fechaActualizacion: String,
    val comentarioEstado: String?,
    val fechaCierre: String?,
    val solucion: String?,
    val solicitudId: String? = null
)

data class CambioEstadoRequest(
    val estado: String,
    val comentario: String
)

data class FotoGuiaDto(
    val id: String,
    val uri: String,
    val fechaCaptura: String
)

data class GuiaDto(
    val id: String,
    val numero: Int,
    val ticketId: String,
    val equipoId: String,
    val direccion: String,
    val latitud: Double?,
    val longitud: Double?,
    val fecha: String,
    val tecnico: String,
    val trabajoRealizado: String,
    val repuestos: String,
    val observaciones: String,
    val recibidoPor: String,
    val fotos: List<FotoGuiaDto> = emptyList()
)

data class ResumenDto(
    val total: Long,
    val pendientes: Long,
    val terminados: Long,
    val porEstado: Map<String, Long> = emptyMap()
)

data class InspeccionDto(
    val id: String,
    val ticketId: String,
    val guiaId: String?,
    val inspectorCorreo: String,
    val inspectorNombre: String?,
    val asignadaPor: String?,
    val motivo: String?,
    val estado: String,
    val resultado: String?,
    val comentario: String?,
    val fotoUri: String?,
    val latitud: Double?,
    val longitud: Double?,
    val distanciaMetros: Double?,
    val fechaAsignacion: String,
    val fechaInspeccion: String?,
    val fechaActualizacion: String
)

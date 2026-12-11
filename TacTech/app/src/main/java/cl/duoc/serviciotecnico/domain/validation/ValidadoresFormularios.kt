package cl.duoc.serviciotecnico.domain.validation

import cl.duoc.serviciotecnico.domain.model.EstadoTicket
import cl.duoc.serviciotecnico.domain.model.ResultadoInspeccion
import cl.duoc.serviciotecnico.domain.model.Rol

/*
 * Un validador por formulario de la aplicacion.
 *
 * Cada uno recibe los valores escritos y devuelve un mapa campo -> mensaje de error.
 * Un mapa vacio significa que el formulario es valido. La interfaz nunca decide
 * si algo es valido: solo pinta lo que este mapa le dice.
 */

// ---------------------------------------------------------------- Login

enum class CampoLogin { CORREO, CLAVE }

object ValidadorLogin {
    fun validar(correo: String, clave: String): Map<CampoLogin, String> = buildMap {
        Validaciones.correo(correo)?.let { put(CampoLogin.CORREO, it) }
        Validaciones.largoMinimo(clave, 6, "La contraseña")?.let { put(CampoLogin.CLAVE, it) }
    }
}

// ---------------------------------------------------------------- Solicitud (cliente)

enum class CampoSolicitud { TITULO, DESCRIPCION, DIRECCION, NOMBRE_EQUIPO, MODELO, SERIE }

data class DatosSolicitud(
    val titulo: String,
    val descripcion: String,
    val direccion: String,
    val nombreEquipo: String,
    val modelo: String,
    val serie: String
)

object ValidadorSolicitud {
    fun validar(d: DatosSolicitud): Map<CampoSolicitud, String> = buildMap {
        Validaciones.rango(d.titulo, 5, 60, "El titulo")?.let { put(CampoSolicitud.TITULO, it) }
        Validaciones.rango(d.descripcion, 10, 500, "La descripcion")?.let { put(CampoSolicitud.DESCRIPCION, it) }
        Validaciones.rango(d.direccion, 5, 120, "La direccion")?.let { put(CampoSolicitud.DIRECCION, it) }
        Validaciones.rango(d.nombreEquipo, 3, 60, "El nombre del equipo")?.let { put(CampoSolicitud.NOMBRE_EQUIPO, it) }
        Validaciones.rango(d.modelo, 2, 40, "El modelo")?.let { put(CampoSolicitud.MODELO, it) }
        Validaciones.serie(d.serie)?.let { put(CampoSolicitud.SERIE, it) }
    }

    /** Motivo de cancelacion (cliente) o de rechazo (administrador). */
    fun validarMotivo(motivo: String): String? = Validaciones.rango(motivo, 5, 300, "El motivo")
}

// ---------------------------------------------------------------- Confirmar solicitud (administrador)

object ValidadorConfirmacion {
    /** Para crear el ticket hay que asignar un tecnico. */
    fun validar(tecnicoCorreo: String?): String? =
        if (tecnicoCorreo.isNullOrBlank()) "Debes asignar un tecnico al ticket" else null
}

// ---------------------------------------------------------------- Usuario (administrador)

enum class CampoUsuario { NOMBRE, CORREO, CLAVE, EMPRESA, PREGUNTA, RESPUESTA }

object ValidadorUsuario {
    /**
     * @param esNuevo al crear la clave y la pregunta de seguridad son obligatorias (cualquier rol);
     *   al editar, vacias = no cambiarlas.
     * @param pregunta pregunta de seguridad elegida ("" = ninguna).
     * @param respuesta obligatoria si hay pregunta.
     */
    fun validar(
        nombre: String,
        correo: String,
        clave: String,
        rol: Rol,
        empresaId: Long?,
        esNuevo: Boolean,
        pregunta: String = "",
        respuesta: String = ""
    ): Map<CampoUsuario, String> = buildMap {
        Validaciones.nombrePersona(nombre, "El nombre")?.let { put(CampoUsuario.NOMBRE, it) }
        Validaciones.correo(correo)?.let { put(CampoUsuario.CORREO, it) }
        if (esNuevo || clave.isNotEmpty()) {
            Validaciones.rango(clave, 6, 60, "La contraseña")?.let { put(CampoUsuario.CLAVE, it) }
        }
        // Regla de negocio: todo cliente pertenece a una empresa
        if (rol == Rol.CLIENTE && empresaId == null) {
            put(CampoUsuario.EMPRESA, "Un cliente debe pertenecer a una empresa")
        }
        // Regla: todo usuario nace con pregunta de seguridad para poder recuperar su contraseña
        if (esNuevo && pregunta.isBlank()) {
            put(CampoUsuario.PREGUNTA, "Elige una pregunta de seguridad")
        }
        if (esNuevo || pregunta.isNotBlank()) {
            Validaciones.rango(respuesta, 2, 60, "La respuesta")?.let { put(CampoUsuario.RESPUESTA, it) }
        }
    }
}

// ---------------------------------------------------------------- Empresa (administrador)

enum class CampoEmpresa { NOMBRE, RUT, DIRECCION, TELEFONO }

object ValidadorEmpresa {
    fun validar(nombre: String, rut: String, direccion: String, telefono: String): Map<CampoEmpresa, String> = buildMap {
        Validaciones.rango(nombre, 2, 80, "El nombre")?.let { put(CampoEmpresa.NOMBRE, it) }
        Validaciones.rut(rut)?.let { put(CampoEmpresa.RUT, it) }
        Validaciones.rango(direccion, 5, 120, "La direccion")?.let { put(CampoEmpresa.DIRECCION, it) }
        Validaciones.telefonoOpcional(telefono)?.let { put(CampoEmpresa.TELEFONO, it) }
    }
}

// ---------------------------------------------------------------- Guia / reporte tecnico

enum class CampoGuia { DIRECCION, TECNICO, RECIBIDO_POR, TRABAJO, REPUESTOS, OBSERVACIONES, FOTOS, UBICACION }

data class DatosGuia(
    val direccion: String,
    val tecnico: String,
    val recibidoPor: String,
    val trabajoRealizado: String,
    val repuestos: String,
    val observaciones: String,
    val cantidadFotos: Int = 0,
    val tieneUbicacion: Boolean = false
)

object ValidadorGuia {
    const val MAX_FOTOS = 15

    fun validar(d: DatosGuia): Map<CampoGuia, String> = buildMap {
        Validaciones.rango(d.direccion, 5, 120, "La direccion")?.let { put(CampoGuia.DIRECCION, it) }
        Validaciones.nombrePersona(d.tecnico, "El nombre del tecnico")?.let { put(CampoGuia.TECNICO, it) }
        Validaciones.nombrePersona(d.recibidoPor, "Quien recibe")?.let { put(CampoGuia.RECIBIDO_POR, it) }
        Validaciones.rango(d.trabajoRealizado, 10, 500, "El trabajo realizado")?.let { put(CampoGuia.TRABAJO, it) }
        // Opcionales: solo se limita el largo
        Validaciones.largoMaximo(d.repuestos, 200, "Repuestos")?.let { put(CampoGuia.REPUESTOS, it) }
        Validaciones.largoMaximo(d.observaciones, 300, "Observaciones")?.let { put(CampoGuia.OBSERVACIONES, it) }
        // Evidencia obligatoria del reporte: al menos una foto y la geolocalizacion
        when {
            d.cantidadFotos == 0 -> put(CampoGuia.FOTOS, "Debes adjuntar al menos una fotografia de evidencia")
            d.cantidadFotos > MAX_FOTOS -> put(CampoGuia.FOTOS, "Maximo $MAX_FOTOS fotografias por reporte")
        }
        if (!d.tieneUbicacion) put(CampoGuia.UBICACION, "Toma una foto: la ubicacion de la visita se registra con ella")
    }
}

// ---------------------------------------------------------------- Cambio de estado

enum class CampoCambioEstado { ESTADO, COMENTARIO }

object ValidadorCambioEstado {

    /**
     * Estados que se pueden elegir desde el estado actual.
     * El tecnico ve los intermedios y Cerrado. El administrador ademas puede Cancelar.
     */
    fun estadosDisponibles(actual: EstadoTicket, esAdministrador: Boolean = false): List<EstadoTicket> {
        val finales = if (esAdministrador) listOf(EstadoTicket.CERRADO, EstadoTicket.CANCELADO)
        else listOf(EstadoTicket.CERRADO)
        return (EstadoTicket.intermedios + finales).filter { it != actual }
    }

    fun validar(
        actual: EstadoTicket,
        seleccionado: EstadoTicket?,
        comentario: String,
        cantidadDeGuias: Int,
        esAdministrador: Boolean = false
    ): Map<CampoCambioEstado, String> = buildMap {
        when {
            seleccionado == null -> put(CampoCambioEstado.ESTADO, "Selecciona el nuevo estado")
            seleccionado == actual -> put(CampoCambioEstado.ESTADO, "El ticket ya esta en ese estado")
            seleccionado == EstadoTicket.CANCELADO && !esAdministrador ->
                put(CampoCambioEstado.ESTADO, "Solo el administrador puede cancelar un ticket")
            // Regla de negocio: no se cierra un ticket sin al menos una guia emitida
            seleccionado == EstadoTicket.CERRADO && cantidadDeGuias == 0 ->
                put(CampoCambioEstado.ESTADO, "Para cerrar el ticket debes emitir al menos una guia")
        }
        val nombre = when (seleccionado) {
            EstadoTicket.CERRADO -> "La solucion"
            EstadoTicket.CANCELADO -> "El motivo"
            else -> "El comentario"
        }
        Validaciones.rango(comentario, 5, 300, nombre)?.let { put(CampoCambioEstado.COMENTARIO, it) }
    }
}

// ---------------------------------------------------------------- Solicitar cuenta (registro publico)

enum class CampoRegistro { NOMBRE, CORREO, CLAVE, CONFIRMACION, EMPRESA, PREGUNTA, RESPUESTA }

data class DatosRegistro(
    val nombre: String,
    val correo: String,
    val clave: String,
    val confirmacion: String,
    val rol: Rol,
    val empresaId: Long?,
    val pregunta: String,
    val respuesta: String
)

object ValidadorRegistro {
    fun validar(d: DatosRegistro): Map<CampoRegistro, String> = buildMap {
        Validaciones.nombrePersona(d.nombre, "El nombre")?.let { put(CampoRegistro.NOMBRE, it) }
        Validaciones.correo(d.correo)?.let { put(CampoRegistro.CORREO, it) }
        Validaciones.rango(d.clave, 6, 60, "La contraseña")?.let { put(CampoRegistro.CLAVE, it) }
        Validaciones.confirmacion(d.clave, d.confirmacion)?.let { put(CampoRegistro.CONFIRMACION, it) }
        // Regla de negocio: solo los clientes pertenecen a una empresa
        if (d.rol == Rol.CLIENTE && d.empresaId == null) put(CampoRegistro.EMPRESA, "Elige la empresa a la que perteneces")
        if (d.pregunta.isBlank()) put(CampoRegistro.PREGUNTA, "Elige una pregunta de seguridad")
        Validaciones.rango(d.respuesta, 2, 60, "La respuesta")?.let { put(CampoRegistro.RESPUESTA, it) }
    }
}

// ---------------------------------------------------------------- Cambiar la clave temporal

enum class CampoCambioClave { TEMPORAL, NUEVA, CONFIRMACION }

object ValidadorCambioClave {
    fun validar(temporal: String, nueva: String, confirmacion: String): Map<CampoCambioClave, String> = buildMap {
        Validaciones.obligatorio(temporal, "La contraseña temporal")?.let { put(CampoCambioClave.TEMPORAL, it) }
        val errorNueva = Validaciones.rango(nueva, 6, 60, "La nueva contraseña")
            ?: if (nueva == temporal) "Debe ser distinta de la contraseña temporal" else null
        errorNueva?.let { put(CampoCambioClave.NUEVA, it) }
        Validaciones.confirmacion(nueva, confirmacion)?.let { put(CampoCambioClave.CONFIRMACION, it) }
    }
}

// ---------------------------------------------------------------- Recuperar contraseña

enum class CampoRecuperar { CORREO, RESPUESTA, CLAVE, CONFIRMACION }

object ValidadorRecuperar {
    /** Paso 1: solo el correo. */
    fun validarCorreo(correo: String): Map<CampoRecuperar, String> = buildMap {
        Validaciones.correo(correo)?.let { put(CampoRecuperar.CORREO, it) }
    }

    /** Paso 2: respuesta de seguridad y la nueva contraseña repetida. */
    fun validar(correo: String, respuesta: String, clave: String, confirmacion: String): Map<CampoRecuperar, String> =
        buildMap {
            putAll(validarCorreo(correo))
            Validaciones.obligatorio(respuesta, "La respuesta")?.let { put(CampoRecuperar.RESPUESTA, it) }
            Validaciones.rango(clave, 6, 60, "La nueva contraseña")?.let { put(CampoRecuperar.CLAVE, it) }
            Validaciones.confirmacion(clave, confirmacion)?.let { put(CampoRecuperar.CONFIRMACION, it) }
        }
}

// ---------------------------------------------------------------- Mi perfil

enum class CampoPerfil { NOMBRE, CLAVE_ACTUAL, CLAVE_NUEVA, CONFIRMACION, RESPUESTA }

data class DatosPerfil(
    val nombre: String,
    val claveActual: String,
    val claveNueva: String,
    val confirmacion: String,
    /** true si el usuario eligio una pregunta de seguridad nueva. */
    val cambiaPregunta: Boolean,
    val respuesta: String
)

object ValidadorPerfil {
    fun validar(d: DatosPerfil): Map<CampoPerfil, String> = buildMap {
        Validaciones.nombrePersona(d.nombre, "El nombre")?.let { put(CampoPerfil.NOMBRE, it) }
        // La clave actual confirma que quien edita es el dueño de la cuenta
        Validaciones.obligatorio(d.claveActual, "La contraseña actual")?.let { put(CampoPerfil.CLAVE_ACTUAL, it) }
        // Nueva contraseña opcional: vacia = no cambiarla
        if (d.claveNueva.isNotEmpty()) {
            Validaciones.rango(d.claveNueva, 6, 60, "La nueva contraseña")?.let { put(CampoPerfil.CLAVE_NUEVA, it) }
            Validaciones.confirmacion(d.claveNueva, d.confirmacion)?.let { put(CampoPerfil.CONFIRMACION, it) }
        }
        if (d.cambiaPregunta) {
            Validaciones.rango(d.respuesta, 2, 60, "La respuesta")?.let { put(CampoPerfil.RESPUESTA, it) }
        }
    }
}

// ---------------------------------------------------------------- Inspeccion en terreno

enum class CampoInspeccion { RESULTADO, COMENTARIO, FOTO, UBICACION }

data class DatosInspeccion(
    val resultado: ResultadoInspeccion?,
    val comentario: String,
    val tieneFoto: Boolean,
    val tieneUbicacion: Boolean
)

object ValidadorInspeccion {
    fun validar(d: DatosInspeccion): Map<CampoInspeccion, String> = buildMap {
        if (d.resultado == null) put(CampoInspeccion.RESULTADO, "Indica si el trabajo esta conforme o no")
        Validaciones.rango(d.comentario, 10, 500, "El comentario")?.let { put(CampoInspeccion.COMENTARIO, it) }
        // Evidencia obligatoria: la foto del inspector y su ubicacion actual
        if (!d.tieneFoto) put(CampoInspeccion.FOTO, "Debes tomar una fotografia de la visita")
        if (!d.tieneUbicacion) put(CampoInspeccion.UBICACION, "Toma la foto: tu ubicacion se registra con ella")
    }
}

// ---------------------------------------------------------------- Asignar inspeccion (administrador)

enum class CampoAsignacion { TICKET, INSPECTOR, MOTIVO }

object ValidadorAsignacion {
    fun validar(ticketId: String?, inspectorCorreo: String?, motivo: String): Map<CampoAsignacion, String> = buildMap {
        if (ticketId == null) put(CampoAsignacion.TICKET, "Elige el ticket a fiscalizar")
        if (inspectorCorreo == null) put(CampoAsignacion.INSPECTOR, "Elige un inspector")
        Validaciones.rango(motivo, 5, 300, "El motivo")?.let { put(CampoAsignacion.MOTIVO, it) }
    }
}

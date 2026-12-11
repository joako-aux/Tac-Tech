package cl.duoc.serviciotecnico.testutil

import cl.duoc.serviciotecnico.data.remote.dto.ImagenRequest
import cl.duoc.serviciotecnico.data.remote.dto.FotoPerfilRequest
import cl.duoc.serviciotecnico.data.remote.dto.RegistroRequest
import cl.duoc.serviciotecnico.data.remote.ApiService
import cl.duoc.serviciotecnico.data.remote.dto.CambioEstadoRequest
import cl.duoc.serviciotecnico.data.remote.dto.ConfirmarSolicitudRequest
import cl.duoc.serviciotecnico.data.remote.dto.CorreoRequest
import cl.duoc.serviciotecnico.data.remote.dto.InspeccionDto
import cl.duoc.serviciotecnico.data.remote.dto.PerfilRequest
import cl.duoc.serviciotecnico.data.remote.dto.PreguntaDto
import cl.duoc.serviciotecnico.data.remote.dto.RecuperarClaveRequest
import cl.duoc.serviciotecnico.data.remote.dto.EmpresaDto
import cl.duoc.serviciotecnico.data.remote.dto.EquipoDto
import cl.duoc.serviciotecnico.data.remote.dto.GuiaDto
import cl.duoc.serviciotecnico.data.remote.dto.LoginRequest
import cl.duoc.serviciotecnico.data.remote.dto.MotivoRequest
import cl.duoc.serviciotecnico.data.remote.dto.ResumenDto
import cl.duoc.serviciotecnico.data.remote.dto.SolicitudDto
import cl.duoc.serviciotecnico.data.remote.dto.TicketDto
import cl.duoc.serviciotecnico.data.remote.dto.UsuarioDto
import cl.duoc.serviciotecnico.data.remote.dto.UsuarioRequest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.Response

/**
 * Microservicio tactech-backend falso, en memoria.
 *
 * Simula las respuestas del servidor sin red: guarda lo que recibe, devuelve listas filtradas
 * y permite forzar fallas para probar los caminos de error:
 * - [fallaRed]: toda llamada lanza esta excepcion (ej: IOException = sin internet).
 * - [conflictos]: ids que responden 409 al subirlos (el servidor ya los proceso).
 * - [llamadas]: registro de lo que la app pidio, para verificar el orden y los filtros.
 */
class ApiServiceFalsa : ApiService {

    var fallaRed: Exception? = null
    var conflictos: Set<String> = emptySet()
    val llamadas = mutableListOf<String>()

    // ---------- "Base de datos" del servidor ----------
    var usuarioLogin: UsuarioDto? = null
    val usuarios = mutableListOf<UsuarioDto>()
    val empresas = mutableListOf<EmpresaDto>()
    val solicitudes = mutableListOf<SolicitudDto>()
    val equipos = mutableListOf<EquipoDto>()
    val tickets = mutableListOf<TicketDto>()
    val guias = mutableListOf<GuiaDto>()
    val inspecciones = mutableListOf<InspeccionDto>()

    /** Cuentas para registro / recuperacion / perfil: correo -> (pregunta, respuesta, clave). */
    val cuentas = mutableMapOf<String, Triple<String, String, String>>()
    var ultimoPerfil: PerfilRequest? = null
    var ultimoUsuario: UsuarioRequest? = null

    /** Respuesta de POST /confirmar (el ticket que crea el servidor). */
    var ticketConfirmado: TicketDto? = null

    private fun registrar(llamada: String) {
        llamadas += llamada
        fallaRed?.let { throw it }
    }

    private fun conflicto(id: String) {
        if (id in conflictos) throw errorHttp(409, """{"estado":409,"mensaje":"Ya fue procesada"}""")
    }

    private fun noEncontrado(): Response<Unit> =
        Response.error(404, """{"estado":404,"mensaje":"No existe"}""".toResponseBody("application/json".toMediaType()))

    // ---------- Autenticacion y usuarios ----------

    override suspend fun login(datos: LoginRequest): UsuarioDto {
        registrar("login")
        return usuarioLogin ?: throw errorHttp(401, """{"estado":401,"mensaje":"Credenciales invalidas"}""")
    }

    override suspend fun usuarios(rol: String?): List<UsuarioDto> {
        registrar("usuarios(rol=$rol)")
        return usuarios.filter { rol == null || it.rol == rol }
    }

    override suspend fun crearUsuario(datos: UsuarioRequest): UsuarioDto {
        registrar("crearUsuario")
        ultimoUsuario = datos
        val nuevo = UsuarioDto((usuarios.size + 1).toLong(), datos.nombre, datos.correo, datos.rol, datos.activo, datos.empresaId,
            preguntaSeguridad = datos.preguntaSeguridad)
        usuarios += nuevo
        // Como el backend: la pregunta queda lista para recuperar la contraseña
        if (datos.preguntaSeguridad != null && datos.respuestaSeguridad != null && datos.clave != null) {
            cuentas[datos.correo] = Triple(datos.preguntaSeguridad, datos.respuestaSeguridad, datos.clave)
        }
        return nuevo
    }

    override suspend fun actualizarUsuario(id: Long, datos: UsuarioRequest): UsuarioDto {
        registrar("actualizarUsuario($id)")
        ultimoUsuario = datos
        val previo = usuarios.firstOrNull { it.id == id }
        val actualizado = UsuarioDto(id, datos.nombre, datos.correo, datos.rol, datos.activo, datos.empresaId,
            principal = previo?.principal ?: false, puedeAprobar = datos.puedeAprobar ?: previo?.puedeAprobar ?: false)
        usuarios.replaceAll { if (it.id == id) actualizado else it }
        return actualizado
    }

    override suspend fun eliminarUsuario(id: Long): Response<Unit> {
        registrar("eliminarUsuario($id)")
        return if (usuarios.removeIf { it.id == id }) Response.success(Unit) else noEncontrado()
    }

    // ---------- Registro publico con aprobacion ----------

    /** Correos con permiso de aprobar (como el principal y los que el autoriza). */
    val aprobadores = mutableSetOf<String>()
    var ultimoRegistro: RegistroRequest? = null
    var ultimaFoto: FotoPerfilRequest? = null

    private fun prohibido(): Nothing =
        throw errorHttp(403, """{"estado":403,"mensaje":"No tienes permiso para aprobar usuarios"}""")

    override suspend fun registrar(datos: RegistroRequest): UsuarioDto {
        registrar("registro(${datos.correo})")
        ultimoRegistro = datos
        if (usuarios.any { it.correo == datos.correo }) {
            throw errorHttp(409, """{"estado":409,"mensaje":"Ya existe una cuenta o una solicitud con el correo ${datos.correo}"}""")
        }
        val nuevo = UsuarioDto((usuarios.size + 1).toLong(), datos.nombre, datos.correo, datos.rol, true, datos.empresaId,
            preguntaSeguridad = datos.preguntaSeguridad, estadoCuenta = "PENDIENTE")
        usuarios += nuevo
        return nuevo
    }

    override suspend fun usuariosPendientes(aprobador: String): List<UsuarioDto> {
        registrar("pendientes($aprobador)")
        if (aprobador !in aprobadores) prohibido()
        return usuarios.filter { it.pendiente }
    }

    override suspend fun aprobarUsuario(id: Long, aprobador: String): UsuarioDto {
        registrar("aprobar($id)")
        if (aprobador !in aprobadores) prohibido()
        val u = usuarios.firstOrNull { it.id == id && it.pendiente }
            ?: throw errorHttp(409, """{"estado":409,"mensaje":"Esa cuenta ya no esta pendiente de aprobacion"}""")
        val aprobado = u.copy(estadoCuenta = "ACTIVA")
        usuarios.replaceAll { if (it.id == id) aprobado else it }
        return aprobado
    }

    override suspend fun rechazarUsuario(id: Long, aprobador: String): Response<Unit> {
        registrar("rechazar($id)")
        if (aprobador !in aprobadores) prohibido()
        return if (usuarios.removeIf { it.id == id && it.pendiente }) Response.success(Unit) else noEncontrado()
    }

    override suspend fun guardarFotoPerfil(datos: FotoPerfilRequest): UsuarioDto {
        registrar("foto(${datos.correo})")
        ultimaFoto = datos
        val base = usuarios.firstOrNull { it.correo == datos.correo } ?: usuarioLogin
            ?: throw errorHttp(404, """{"estado":404,"mensaje":"No existe el usuario"}""")
        return base.copy(fotoActualizada = "2026-12-11T10:00:00")
    }

    override suspend fun quitarFotoPerfil(correo: String): UsuarioDto {
        registrar("quitarFoto($correo)")
        val base = usuarios.firstOrNull { it.correo == correo } ?: usuarioLogin
            ?: throw errorHttp(404, """{"estado":404,"mensaje":"No existe el usuario"}""")
        return base.copy(fotoActualizada = null)
    }

    // ---------- Imagenes de evidencias ----------

    /** id -> imagen en Base64, como la tabla imagenes_evidencia. */
    val imagenes = mutableMapOf<String, String>()
    var conflictosImagen: Set<String> = emptySet()
    var errorImagen: Int? = null

    override suspend fun subirImagen(id: String, datos: ImagenRequest): Response<Unit> {
        registrar("imagen($id)")
        if (id in conflictosImagen) {
            return Response.error(409, """{"estado":409,"mensaje":"La imagen supera los 3 MB"}""".toResponseBody("application/json".toMediaType()))
        }
        errorImagen?.let { return Response.error(it, "{}".toResponseBody("application/json".toMediaType())) }
        imagenes[id] = datos.imagenBase64
        return Response.success(Unit)
    }

    // ---------- Cuenta propia ----------

    override suspend fun preguntaDeSeguridad(datos: CorreoRequest): PreguntaDto {
        registrar("pregunta(${datos.correo})")
        val cuenta = cuentas[datos.correo] ?: throw errorHttp(404, """{"estado":404,"mensaje":"No existe una cuenta con ese correo"}""")
        return PreguntaDto(cuenta.first)
    }

    override suspend fun recuperarClave(datos: RecuperarClaveRequest): Response<Unit> {
        registrar("recuperar(${datos.correo})")
        val cuenta = cuentas[datos.correo] ?: return noEncontrado()
        if (!cuenta.second.equals(datos.respuesta.trim(), ignoreCase = true)) {
            return Response.error(401, """{"estado":401,"mensaje":"La respuesta de seguridad no es correcta"}""".toResponseBody("application/json".toMediaType()))
        }
        cuentas[datos.correo] = cuenta.copy(third = datos.claveNueva)
        return Response.success(Unit)
    }

    override suspend fun actualizarPerfil(datos: PerfilRequest): UsuarioDto {
        registrar("perfil(${datos.correo})")
        ultimoPerfil = datos
        val cuenta = cuentas[datos.correo]
        if (cuenta != null && cuenta.third != datos.claveActual) {
            throw errorHttp(401, """{"estado":401,"mensaje":"La contraseña actual no es correcta"}""")
        }
        val pregunta = datos.preguntaSeguridad ?: cuenta?.first
        if (cuenta != null) {
            cuentas[datos.correo] = Triple(pregunta ?: cuenta.first, datos.respuestaSeguridad ?: cuenta.second, datos.claveNueva ?: cuenta.third)
        }
        val base = usuarios.firstOrNull { it.correo == datos.correo } ?: usuarioLogin
        return UsuarioDto(base?.id ?: 1L, datos.nombre, datos.correo, base?.rol ?: "CLIENTE", true, base?.empresaId,
            base?.empresaNombre, pregunta, principal = base?.principal ?: false, puedeAprobar = base?.puedeAprobar ?: false,
            claveTemporal = false, fotoActualizada = base?.fotoActualizada)
    }

    // ---------- Empresas ----------

    override suspend fun empresas(): List<EmpresaDto> {
        registrar("empresas")
        return empresas.toList()
    }

    override suspend fun crearEmpresa(datos: EmpresaDto): EmpresaDto {
        registrar("crearEmpresa")
        val nueva = datos.copy(id = (empresas.size + 1).toLong())
        empresas += nueva
        return nueva
    }

    override suspend fun actualizarEmpresa(id: Long, datos: EmpresaDto): EmpresaDto {
        registrar("actualizarEmpresa($id)")
        empresas.replaceAll { if (it.id == id) datos else it }
        return datos
    }

    override suspend fun eliminarEmpresa(id: Long): Response<Unit> {
        registrar("eliminarEmpresa($id)")
        return if (empresas.removeIf { it.id == id }) Response.success(Unit) else noEncontrado()
    }

    // ---------- Solicitudes ----------

    override suspend fun solicitudes(estado: String?, cliente: String?): List<SolicitudDto> {
        registrar("solicitudes(cliente=$cliente)")
        return solicitudes.filter { (estado == null || it.estado == estado) && (cliente == null || it.clienteCorreo == cliente) }
    }

    override suspend fun guardarSolicitud(id: String, solicitud: SolicitudDto): SolicitudDto {
        registrar("guardarSolicitud($id)")
        conflicto(id)
        solicitudes.removeIf { it.id == id }
        solicitudes += solicitud
        return solicitud
    }

    override suspend fun rechazarSolicitud(id: String, datos: MotivoRequest): SolicitudDto {
        registrar("rechazarSolicitud($id)")
        conflicto(id)
        val actual = solicitudes.first { it.id == id }
        val rechazada = actual.copy(estado = "RECHAZADA", motivo = datos.motivo)
        solicitudes.replaceAll { if (it.id == id) rechazada else it }
        return rechazada
    }

    override suspend fun confirmarSolicitud(id: String, datos: ConfirmarSolicitudRequest): TicketDto {
        registrar("confirmarSolicitud($id,${datos.tecnicoCorreo},${datos.prioridad})")
        conflicto(id)
        val creado = ticketConfirmado ?: throw errorHttp(404, """{"estado":404,"mensaje":"Tecnico no encontrado"}""")
        // Igual que el backend: en una transaccion confirma la solicitud y crea el ticket
        solicitudes.replaceAll { if (it.id == id) it.copy(estado = "CONFIRMADA", ticketId = creado.id) else it }
        tickets.removeIf { it.id == creado.id }
        tickets += creado
        return creado
    }

    // ---------- Equipos ----------

    override suspend fun equipos(): List<EquipoDto> {
        registrar("equipos")
        return equipos.toList()
    }

    override suspend fun guardarEquipo(id: String, equipo: EquipoDto): EquipoDto {
        registrar("guardarEquipo($id)")
        conflicto(id)
        equipos.removeIf { it.id == id }
        equipos += equipo
        return equipo
    }

    // ---------- Tickets ----------

    override suspend fun tickets(estado: String?, tecnico: String?, cliente: String?): List<TicketDto> {
        registrar("tickets(tecnico=$tecnico,cliente=$cliente)")
        val idsDelCliente = solicitudes.filter { it.clienteCorreo == cliente }.map { it.id }.toSet()
        return tickets.filter {
            (tecnico == null || it.tecnicoCorreo == tecnico) && (cliente == null || it.solicitudId in idsDelCliente)
        }
    }

    override suspend fun resumen(): ResumenDto {
        registrar("resumen")
        return ResumenDto(total = tickets.size.toLong(), pendientes = 0, terminados = 0)
    }

    override suspend fun crearTicket(ticket: TicketDto): TicketDto {
        registrar("crearTicket")
        tickets += ticket
        return ticket
    }

    override suspend fun guardarTicket(id: String, ticket: TicketDto): TicketDto {
        registrar("guardarTicket($id)")
        conflicto(id)
        tickets.removeIf { it.id == id }
        tickets += ticket
        return ticket
    }

    override suspend fun cambiarEstado(id: String, cambio: CambioEstadoRequest): TicketDto {
        registrar("cambiarEstado($id)")
        val actualizado = tickets.first { it.id == id }.copy(estado = cambio.estado, comentarioEstado = cambio.comentario)
        tickets.replaceAll { if (it.id == id) actualizado else it }
        return actualizado
    }

    override suspend fun eliminarTicket(id: String): Response<Unit> {
        registrar("eliminarTicket($id)")
        return if (tickets.removeIf { it.id == id }) Response.success(Unit) else noEncontrado()
    }

    // ---------- Guias ----------

    override suspend fun guias(ticketId: String?, tecnico: String?): List<GuiaDto> {
        registrar("guias(tecnico=$tecnico)")
        return guias.filter { ticketId == null || it.ticketId == ticketId }
    }

    override suspend fun guardarGuia(id: String, guia: GuiaDto): GuiaDto {
        registrar("guardarGuia($id)")
        conflicto(id)
        guias.removeIf { it.id == id }
        guias += guia
        return guia
    }

    // ---------- Inspecciones ----------

    override suspend fun inspecciones(inspector: String?): List<InspeccionDto> {
        registrar("inspecciones(inspector=$inspector)")
        return inspecciones.filter { inspector == null || it.inspectorCorreo == inspector }
    }

    override suspend fun guardarInspeccion(id: String, inspeccion: InspeccionDto): InspeccionDto {
        registrar("guardarInspeccion($id)")
        conflicto(id)
        inspecciones.removeIf { it.id == id }
        inspecciones += inspeccion
        return inspeccion
    }
}

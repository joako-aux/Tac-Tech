package cl.duoc.serviciotecnico.data.remote

import cl.duoc.serviciotecnico.data.remote.dto.ImagenRequest
import cl.duoc.serviciotecnico.data.remote.dto.CambioEstadoRequest
import cl.duoc.serviciotecnico.data.remote.dto.ConfirmarSolicitudRequest
import cl.duoc.serviciotecnico.data.remote.dto.CorreoRequest
import cl.duoc.serviciotecnico.data.remote.dto.EmpresaDto
import cl.duoc.serviciotecnico.data.remote.dto.FotoPerfilRequest
import cl.duoc.serviciotecnico.data.remote.dto.MotivoRequest
import cl.duoc.serviciotecnico.data.remote.dto.SolicitudDto
import cl.duoc.serviciotecnico.data.remote.dto.UsuarioRequest
import cl.duoc.serviciotecnico.data.remote.dto.EquipoDto
import cl.duoc.serviciotecnico.data.remote.dto.GuiaDto
import cl.duoc.serviciotecnico.data.remote.dto.InspeccionDto
import cl.duoc.serviciotecnico.data.remote.dto.LoginRequest
import cl.duoc.serviciotecnico.data.remote.dto.PerfilRequest
import cl.duoc.serviciotecnico.data.remote.dto.PreguntaDto
import cl.duoc.serviciotecnico.data.remote.dto.RecuperarClaveRequest
import cl.duoc.serviciotecnico.data.remote.dto.RegistroRequest
import cl.duoc.serviciotecnico.data.remote.dto.ResumenDto
import cl.duoc.serviciotecnico.data.remote.dto.TicketDto
import cl.duoc.serviciotecnico.data.remote.dto.UsuarioDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Contrato HTTP con el microservicio tactech-backend.
 *
 * Todas son funciones suspend: Retrofit las ejecuta fuera del hilo principal y la
 * corrutina espera la respuesta sin bloquear la interfaz.
 *
 * Para sincronizar se usa PUT /{id}: el id (UUID) lo genera la app, asi que enviar
 * el mismo registro dos veces no lo duplica (operacion idempotente).
 */
interface ApiService {

    // ---------- Autenticacion y usuarios ----------

    @POST("api/auth/login")
    suspend fun login(@Body datos: LoginRequest): UsuarioDto

    /** Recuperar contraseña, paso 1: pregunta de seguridad de la cuenta. */
    @POST("api/auth/pregunta")
    suspend fun preguntaDeSeguridad(@Body datos: CorreoRequest): PreguntaDto

    /** Recuperar contraseña, paso 2 (204). 401 si la respuesta no coincide. */
    @POST("api/auth/recuperar")
    suspend fun recuperarClave(@Body datos: RecuperarClaveRequest): Response<Unit>

    /** Mi perfil. 401 si la clave actual no coincide. */
    @PUT("api/auth/perfil")
    suspend fun actualizarPerfil(@Body datos: PerfilRequest): UsuarioDto

    /** rol opcional: TECNICO, CLIENTE, ADMINISTRADOR o INSPECTOR. */
    @GET("api/usuarios")
    suspend fun usuarios(@Query("rol") rol: String? = null): List<UsuarioDto>

    @POST("api/usuarios")
    suspend fun crearUsuario(@Body datos: UsuarioRequest): UsuarioDto

    @PUT("api/usuarios/{id}")
    suspend fun actualizarUsuario(@Path("id") id: Long, @Body datos: UsuarioRequest): UsuarioDto

    @DELETE("api/usuarios/{id}")
    suspend fun eliminarUsuario(@Path("id") id: Long): Response<Unit>

    // ---------- Registro publico y su aprobacion ----------

    /** 201 con la cuenta PENDIENTE; 409 si el correo ya existe. */
    @POST("api/auth/registro")
    suspend fun registrar(@Body datos: RegistroRequest): UsuarioDto

    /** Solicitudes de cuenta por aprobar; 403 si el administrador no tiene el permiso. */
    @GET("api/usuarios/pendientes")
    suspend fun usuariosPendientes(@Query("aprobador") aprobador: String): List<UsuarioDto>

    @POST("api/usuarios/{id}/aprobar")
    suspend fun aprobarUsuario(@Path("id") id: Long, @Query("aprobador") aprobador: String): UsuarioDto

    /** 204: la solicitud se borra. */
    @POST("api/usuarios/{id}/rechazar")
    suspend fun rechazarUsuario(@Path("id") id: Long, @Query("aprobador") aprobador: String): Response<Unit>

    // ---------- Foto de perfil ----------

    /** Imagen de una evidencia, para verla desde otro telefono (204; se reemplaza si ya existe). */
    @PUT("api/imagenes/{id}")
    suspend fun subirImagen(@Path("id") id: String, @Body datos: ImagenRequest): Response<Unit>

    @PUT("api/usuarios/foto")
    suspend fun guardarFotoPerfil(@Body datos: FotoPerfilRequest): UsuarioDto

    @DELETE("api/usuarios/foto")
    suspend fun quitarFotoPerfil(@Query("correo") correo: String): UsuarioDto

    // ---------- Empresas ----------

    @GET("api/empresas")
    suspend fun empresas(): List<EmpresaDto>

    @POST("api/empresas")
    suspend fun crearEmpresa(@Body datos: EmpresaDto): EmpresaDto

    @PUT("api/empresas/{id}")
    suspend fun actualizarEmpresa(@Path("id") id: Long, @Body datos: EmpresaDto): EmpresaDto

    @DELETE("api/empresas/{id}")
    suspend fun eliminarEmpresa(@Path("id") id: Long): Response<Unit>

    // ---------- Solicitudes ----------

    @GET("api/solicitudes")
    suspend fun solicitudes(
        @Query("estado") estado: String? = null,
        @Query("cliente") cliente: String? = null
    ): List<SolicitudDto>

    /** Upsert desde la app del cliente. 409 si el administrador ya la proceso. */
    @PUT("api/solicitudes/{id}")
    suspend fun guardarSolicitud(@Path("id") id: String, @Body solicitud: SolicitudDto): SolicitudDto

    @PUT("api/solicitudes/{id}/rechazar")
    suspend fun rechazarSolicitud(@Path("id") id: String, @Body datos: MotivoRequest): SolicitudDto

    /** Crea el ticket formal asignado al tecnico. */
    @POST("api/solicitudes/{id}/confirmar")
    suspend fun confirmarSolicitud(@Path("id") id: String, @Body datos: ConfirmarSolicitudRequest): TicketDto

    // ---------- Equipos ----------

    @GET("api/equipos")
    suspend fun equipos(): List<EquipoDto>

    @PUT("api/equipos/{id}")
    suspend fun guardarEquipo(@Path("id") id: String, @Body equipo: EquipoDto): EquipoDto

    // ---------- Tickets ----------

    /** estado: PENDIENTES, TERMINADOS o el nombre de un estado. tecnico: correo. Ambos opcionales. */
    @GET("api/tickets")
    suspend fun tickets(
        @Query("estado") estado: String? = null,
        @Query("tecnico") tecnico: String? = null,
        @Query("cliente") cliente: String? = null
    ): List<TicketDto>

    @GET("api/tickets/resumen")
    suspend fun resumen(): ResumenDto

    @POST("api/tickets")
    suspend fun crearTicket(@Body ticket: TicketDto): TicketDto

    @PUT("api/tickets/{id}")
    suspend fun guardarTicket(@Path("id") id: String, @Body ticket: TicketDto): TicketDto

    @PUT("api/tickets/{id}/estado")
    suspend fun cambiarEstado(@Path("id") id: String, @Body cambio: CambioEstadoRequest): TicketDto

    @DELETE("api/tickets/{id}")
    suspend fun eliminarTicket(@Path("id") id: String): Response<Unit>

    // ---------- Guias ----------

    @GET("api/guias")
    suspend fun guias(
        @Query("ticketId") ticketId: String? = null,
        @Query("tecnico") tecnico: String? = null
    ): List<GuiaDto>

    @PUT("api/guias/{id}")
    suspend fun guardarGuia(@Path("id") id: String, @Body guia: GuiaDto): GuiaDto

    // ---------- Inspecciones ----------

    /** inspector: correo (opcional). Sin filtros: todas (administrador). */
    @GET("api/inspecciones")
    suspend fun inspecciones(@Query("inspector") inspector: String? = null): List<InspeccionDto>

    /** Upsert por id. 409 si ya estaba realizada y llega como asignada: gana el servidor. */
    @PUT("api/inspecciones/{id}")
    suspend fun guardarInspeccion(@Path("id") id: String, @Body inspeccion: InspeccionDto): InspeccionDto
}

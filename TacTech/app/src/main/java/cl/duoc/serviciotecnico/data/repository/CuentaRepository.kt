package cl.duoc.serviciotecnico.data.repository

import java.util.Base64
import cl.duoc.serviciotecnico.data.remote.dto.UsuarioDto
import cl.duoc.serviciotecnico.data.remote.dto.RegistroRequest
import cl.duoc.serviciotecnico.data.remote.dto.FotoPerfilRequest
import cl.duoc.serviciotecnico.data.remote.ApiService
import cl.duoc.serviciotecnico.data.remote.Resultado
import cl.duoc.serviciotecnico.data.remote.dto.CorreoRequest
import cl.duoc.serviciotecnico.data.remote.dto.PerfilRequest
import cl.duoc.serviciotecnico.data.remote.dto.RecuperarClaveRequest
import cl.duoc.serviciotecnico.data.remote.dto.aUsuario
import cl.duoc.serviciotecnico.data.remote.llamar
import cl.duoc.serviciotecnico.domain.model.Usuario

/**
 * Operaciones sobre la propia cuenta: solicitar una cuenta (queda pendiente hasta que un
 * administrador la apruebe), recuperar la contraseña, "Mi perfil" y la foto de perfil.
 *
 * Van siempre contra el servidor (como la gestion de usuarios): el correo debe ser unico
 * y la clave y la respuesta de seguridad se encriptan con BCrypt alla, nunca en el telefono.
 */
class CuentaRepository(
    private val api: ApiService,
    private val sesionRepository: SesionRepository
) {

    /** Registro publico: la cuenta queda PENDIENTE. No inicia sesion. */
    suspend fun registrar(datos: RegistroRequest): Resultado<UsuarioDto> = llamar { api.registrar(datos) }

    /** Paso 1 de la recuperacion: la pregunta de seguridad de la cuenta. */
    suspend fun preguntaDe(correo: String): Resultado<String> =
        llamar { api.preguntaDeSeguridad(CorreoRequest(correo.trim().lowercase())).pregunta }

    /** Paso 2: respuesta correcta = nueva contraseña. */
    suspend fun recuperarClave(correo: String, respuesta: String, claveNueva: String): Resultado<Unit> = llamar {
        val r = api.recuperarClave(RecuperarClaveRequest(correo.trim().lowercase(), respuesta, claveNueva))
        if (!r.isSuccessful) throw retrofit2.HttpException(r)
    }

    /** Pregunta de seguridad actual del usuario con sesion (para mostrarla en Mi perfil). */
    suspend fun preguntaActual(correo: String): String? =
        (preguntaDe(correo) as? Resultado.Exito)?.dato

    /** Guarda Mi perfil y actualiza el nombre en la sesion del telefono. */
    suspend fun actualizarPerfil(datos: PerfilRequest): Resultado<Usuario> {
        val r = llamar { api.actualizarPerfil(datos).aUsuario() }
        if (r is Resultado.Exito) sesionRepository.actualizarSesion(r.dato)
        return r
    }

    /**
     * Sube la foto de perfil (JPEG ya comprimido) y deja en la sesion la nueva fecha de la foto,
     * para que la imagen se refresque. No requiere aprobacion: es del propio usuario.
     */
    suspend fun cambiarFoto(correo: String, jpeg: ByteArray): Resultado<Usuario> {
        val base64 = Base64.getEncoder().encodeToString(jpeg)
        val r = llamar { api.guardarFotoPerfil(FotoPerfilRequest(correo, base64)).aUsuario() }
        if (r is Resultado.Exito) sesionRepository.actualizarSesion(r.dato)
        return r
    }

    suspend fun quitarFoto(correo: String): Resultado<Usuario> {
        val r = llamar { api.quitarFotoPerfil(correo).aUsuario() }
        if (r is Resultado.Exito) sesionRepository.actualizarSesion(r.dato)
        return r
    }
}

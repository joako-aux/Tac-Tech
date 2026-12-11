package cl.duoc.serviciotecnico.domain.model

/** Usuario con sesion iniciada. Se guarda en DataStore, nunca su contraseña. */
data class Usuario(
    val correo: String,
    val nombre: String,
    val rol: Rol,
    /** Solo para clientes: empresa a la que pertenecen. */
    val empresaNombre: String? = null,
    /** Administrador principal: no se elimina, aprueba registros y otorga ese permiso. */
    val principal: Boolean = false,
    /** Puede aprobar las solicitudes de cuenta (el principal siempre puede). */
    val puedeAprobar: Boolean = false,
    /** La clave la puso el administrador: debe cambiarla antes de usar la app. */
    val claveTemporal: Boolean = false,
    /** Fecha de la ultima foto de perfil (null = sin foto). Sirve para refrescar la imagen. */
    val fotoActualizada: String? = null
) {
    val esAdministrador: Boolean get() = rol == Rol.ADMINISTRADOR
    val esTecnico: Boolean get() = rol == Rol.TECNICO
    val esCliente: Boolean get() = rol == Rol.CLIENTE
    val esInspector: Boolean get() = rol == Rol.INSPECTOR
}

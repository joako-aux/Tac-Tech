package cl.duoc.serviciotecnico.domain.model

/**
 * Preguntas para recuperar la contraseña sin servicio de correo.
 * La respuesta se guarda en el backend encriptada con BCrypt, igual que la clave.
 */
object PreguntasSeguridad {
    val opciones: List<String> = listOf(
        "¿Cual es el nombre de tu primera mascota?",
        "¿En que ciudad naciste?",
        "¿Como se llamaba tu colegio?",
        "¿Cual es tu comida favorita?",
        "¿Cual es el nombre de la empresa?"
    )
}

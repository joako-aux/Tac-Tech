package cl.duoc.serviciotecnico.domain.model

/** Etapa de una inspeccion en terreno. */
enum class EstadoInspeccion(val etiqueta: String) {
    /** El administrador la encargo (urgencia o reclamo) y el inspector aun no va. */
    ASIGNADA("Asignada"),
    /** El inspector ya fiscalizo y registro el resultado. */
    REALIZADA("Realizada")
}

/** Conclusion del inspector despues de revisar el trabajo en terreno. */
enum class ResultadoInspeccion(val etiqueta: String) {
    CONFORME("Conforme"),
    NO_CONFORME("No conforme")
}

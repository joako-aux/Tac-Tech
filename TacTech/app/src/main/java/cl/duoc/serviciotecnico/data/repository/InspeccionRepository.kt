package cl.duoc.serviciotecnico.data.repository

import cl.duoc.serviciotecnico.data.local.dao.InspeccionDao
import cl.duoc.serviciotecnico.data.local.entity.Inspeccion
import cl.duoc.serviciotecnico.domain.model.EstadoInspeccion
import cl.duoc.serviciotecnico.domain.model.ResultadoInspeccion
import kotlinx.coroutines.flow.Flow
import java.time.LocalDateTime

/** Lo que el inspector registra al terminar su visita. */
data class ResultadoDeVisita(
    val resultado: ResultadoInspeccion,
    val comentario: String,
    val fotoUri: String,
    val latitud: Double,
    val longitud: Double,
    /** null si el ticket aun no tiene un reporte con coordenadas para comparar. */
    val distanciaMetros: Double?
)

/**
 * Inspecciones en terreno (offline-first, igual que los reportes del tecnico):
 * se guardan en Room con pendienteSync = true y SincronizacionRepository las envia.
 */
class InspeccionRepository(private val dao: InspeccionDao) {

    fun observarTodas(): Flow<List<Inspeccion>> = dao.observarTodas()

    fun observarDeInspector(correo: String): Flow<List<Inspeccion>> = dao.observarDeInspector(correo)

    fun observarPorTicket(ticketId: String): Flow<List<Inspeccion>> = dao.observarPorTicket(ticketId)

    fun observar(id: String): Flow<Inspeccion?> = dao.observarPorId(id)

    suspend fun obtener(id: String): Inspeccion? = dao.obtenerPorId(id)

    /** El administrador encarga una inspeccion (urgencia o reclamo del cliente). */
    suspend fun asignar(
        ticketId: String,
        inspectorCorreo: String,
        inspectorNombre: String,
        asignadaPor: String,
        motivo: String
    ): Inspeccion {
        val ahora = LocalDateTime.now()
        val inspeccion = Inspeccion(
            ticketId = ticketId,
            inspectorCorreo = inspectorCorreo,
            inspectorNombre = inspectorNombre,
            asignadaPor = asignadaPor,
            motivo = motivo.trim(),
            estado = EstadoInspeccion.ASIGNADA,
            fechaAsignacion = ahora,
            fechaActualizacion = ahora,
            pendienteSync = true
        )
        dao.insertar(inspeccion)
        return inspeccion
    }

    /**
     * Registra el resultado de la visita.
     * - Si viene [encargoId], completa la inspeccion que asigno el administrador.
     * - Si no, crea una nueva: el inspector eligio libremente el trabajo a fiscalizar.
     */
    suspend fun registrar(
        encargoId: String?,
        ticketId: String,
        guiaId: String?,
        inspectorCorreo: String,
        inspectorNombre: String,
        visita: ResultadoDeVisita
    ): Inspeccion {
        val ahora = LocalDateTime.now()
        val encargo = encargoId?.let { dao.obtenerPorId(it) }
        val base = encargo ?: Inspeccion(
            ticketId = ticketId,
            inspectorCorreo = inspectorCorreo,
            inspectorNombre = inspectorNombre,
            estado = EstadoInspeccion.REALIZADA,
            fechaAsignacion = ahora
        )
        val realizada = base.copy(
            guiaId = guiaId,
            estado = EstadoInspeccion.REALIZADA,
            resultado = visita.resultado,
            comentario = visita.comentario.trim(),
            fotoUri = visita.fotoUri,
            latitud = visita.latitud,
            longitud = visita.longitud,
            distanciaMetros = visita.distanciaMetros,
            fechaInspeccion = ahora,
            fechaActualizacion = ahora,
            pendienteSync = true
        )
        if (encargo != null) dao.actualizar(realizada) else dao.insertar(realizada)
        return realizada
    }
}

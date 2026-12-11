package cl.duoc.serviciotecnico.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import cl.duoc.serviciotecnico.domain.model.EstadoInspeccion
import cl.duoc.serviciotecnico.domain.model.ResultadoInspeccion
import java.time.LocalDateTime
import java.util.UUID

/**
 * Fiscalizacion en terreno del Inspector de area (tabla local de Room).
 *
 * Se guarda primero en el telefono (pendienteSync = true) y se envia al backend al haber
 * conexion, igual que los reportes del tecnico. No tiene claves foraneas: el encargo del
 * administrador puede llegar antes que el ticket al telefono del inspector.
 */
@Entity(tableName = "inspecciones", indices = [Index(value = ["ticketId"]), Index(value = ["inspectorCorreo"])])
data class Inspeccion(
    @PrimaryKey
    val id: String = UUID.randomUUID().toString(),
    val ticketId: String,
    /** Reporte del tecnico con el que se compara la ubicacion (null si aun no hay reportes). */
    val guiaId: String? = null,
    val inspectorCorreo: String,
    val inspectorNombre: String,
    /** Correo del administrador que la encargo; null = el inspector la eligio libremente. */
    val asignadaPor: String? = null,
    val motivo: String? = null,
    val estado: EstadoInspeccion,
    val resultado: ResultadoInspeccion? = null,
    val comentario: String? = null,
    /** Foto tomada por el inspector como evidencia de la visita. */
    val fotoUri: String? = null,
    /** Ubicacion del inspector al fiscalizar. */
    val latitud: Double? = null,
    val longitud: Double? = null,
    /** Metros entre el inspector y el lugar del reporte del tecnico. */
    val distanciaMetros: Double? = null,
    val fechaAsignacion: LocalDateTime = LocalDateTime.now(),
    val fechaInspeccion: LocalDateTime? = null,
    val fechaActualizacion: LocalDateTime = LocalDateTime.now(),
    val pendienteSync: Boolean = true
) {
    val realizada: Boolean get() = estado == EstadoInspeccion.REALIZADA
}

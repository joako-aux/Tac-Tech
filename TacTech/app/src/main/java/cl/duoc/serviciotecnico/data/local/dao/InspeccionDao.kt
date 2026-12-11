package cl.duoc.serviciotecnico.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import cl.duoc.serviciotecnico.data.local.entity.Inspeccion
import kotlinx.coroutines.flow.Flow
import java.time.LocalDateTime

@Dao
interface InspeccionDao {
    /** Panel del administrador: todas, las mas recientes primero. */
    @Query("SELECT * FROM inspecciones ORDER BY fechaActualizacion DESC")
    fun observarTodas(): Flow<List<Inspeccion>>

    /** Panel del inspector: sus encargos y las que realizo. */
    @Query("SELECT * FROM inspecciones WHERE inspectorCorreo = :correo ORDER BY fechaActualizacion DESC")
    fun observarDeInspector(correo: String): Flow<List<Inspeccion>>

    @Query("SELECT * FROM inspecciones WHERE ticketId = :ticketId ORDER BY fechaActualizacion DESC")
    fun observarPorTicket(ticketId: String): Flow<List<Inspeccion>>

    @Query("SELECT * FROM inspecciones WHERE id = :id")
    fun observarPorId(id: String): Flow<Inspeccion?>

    @Query("SELECT * FROM inspecciones WHERE id = :id")
    suspend fun obtenerPorId(id: String): Inspeccion?

    @Insert
    suspend fun insertar(inspeccion: Inspeccion)

    @Update
    suspend fun actualizar(inspeccion: Inspeccion)

    // ---------- Sincronizacion ----------

    @Query("SELECT * FROM inspecciones WHERE pendienteSync = 1")
    suspend fun pendientes(): List<Inspeccion>

    @Query("SELECT id FROM inspecciones WHERE pendienteSync = 1")
    suspend fun idsPendientes(): List<String>

    @Query("SELECT COUNT(*) FROM inspecciones WHERE pendienteSync = 1")
    fun contarPendientes(): Flow<Int>

    /** Solo marca enviado si nadie la modifico mientras viajaba al servidor. */
    @Query("UPDATE inspecciones SET pendienteSync = 0 WHERE id = :id AND fechaActualizacion = :fecha")
    suspend fun marcarSincronizado(id: String, fecha: LocalDateTime)

    @Upsert
    suspend fun upsertTodas(inspecciones: List<Inspeccion>)
}

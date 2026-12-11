package cl.duoc.serviciotecnico.data.local

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import cl.duoc.serviciotecnico.testutil.equipo
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** La base de datos de la app es un Singleton: siempre se obtiene la misma instancia. */
@RunWith(RobolectricTestRunner::class)
class AppDatabaseTest {

    @Test
    fun obtenerDevuelveSiempreLaMismaBaseConSusDao() = runBlocking<Unit> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val base = AppDatabase.obtener(context)

        assertSame(base, AppDatabase.obtener(context))

        base.equipoDao().upsertTodos(listOf(equipo(id = "eq-singleton", serie = "SING-1")))
        assertNotNull(base.equipoDao().obtenerPorId("eq-singleton"))
        assertNotNull(base.ticketDao())
        assertNotNull(base.guiaDao())
        assertNotNull(base.fotoGuiaDao())
        assertNotNull(base.solicitudDao())
        assertNotNull(base.inspeccionDao())
    }

    /**
     * Al subir de version Room revisa que cada tabla (con sus columnas e indices) coincida con
     * las entidades. Se simula una base en la version 6 y una migracion vacia a la 7.
     */
    @Test
    fun elEsquemaDeLaBaseCoincideConLasEntidades() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val nombre = "validacion-esquema.db"
        context.deleteDatabase(nombre)

        val primera = Room.databaseBuilder(context, AppDatabase::class.java, nombre).allowMainThreadQueries().build()
        primera.openHelper.writableDatabase.execSQL("PRAGMA user_version = 6")
        primera.close()

        val sinCambios = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) = Unit
        }
        val migrada = Room.databaseBuilder(context, AppDatabase::class.java, nombre)
            .addMigrations(sinCambios)
            .allowMainThreadQueries()
            .build()

        // Abrirla ejecuta la migracion y la validacion del esquema (lanza excepcion si no coincide)
        assertEquals(7, migrada.openHelper.writableDatabase.version)
        migrada.close()
        context.deleteDatabase(nombre)
    }
}

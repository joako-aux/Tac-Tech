package cl.duoc.serviciotecnico.util

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** La foto de perfil se reduce antes de subirla para que la base de datos no crezca. */
@RunWith(RobolectricTestRunner::class)
class FotoPerfilTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun unaFotoGrandeSeReduceManteniendoLaProporcion() {
        val grande = Bitmap.createBitmap(2048, 1024, Bitmap.Config.ARGB_8888)
        val reducida = FotoPerfil.reducir(grande)
        assertEquals(512, reducida.width)
        assertEquals(256, reducida.height)
    }

    @Test
    fun unaFotoPequenaQuedaIgual() {
        val chica = Bitmap.createBitmap(300, 200, Bitmap.Config.ARGB_8888)
        assertSame(chica, FotoPerfil.reducir(chica))
    }

    @Test
    fun comprimeUnaImagenDelDispositivo() {
        val archivo = File(context.cacheDir, "perfil.png")
        archivo.outputStream().use { Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertNotNull(FotoPerfil.comprimir(context, Uri.fromFile(archivo)))
    }

    @Test
    fun unaImagenQueNoExisteDevuelveNull() {
        assertNull(FotoPerfil.comprimir(context, Uri.fromFile(File(context.cacheDir, "no-existe.jpg"))))
    }
}

package cl.duoc.serviciotecnico.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Prepara una foto antes de subirla (perfil o evidencia): la reduce a [LADO_MAXIMO] px por lado y la
 * comprime en JPEG. Una foto de camara de 3-5 MB queda en ~50-100 KB, liviana para la base de datos.
 */
object FotoPerfil {

    const val LADO_MAXIMO = 512

    /** Fotos de evidencia (reportes e inspecciones): mas grandes para que se vean los detalles. */
    const val LADO_EVIDENCIA = 1280
    const val CALIDAD = 80

    /** null si la imagen no se puede leer (archivo borrado o formato no soportado). */
    fun comprimir(context: Context, uri: Uri, ladoMaximo: Int = LADO_MAXIMO, calidad: Int = CALIDAD): ByteArray? =
        runCatching {
            val original = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                ?: return null
            reducir(original, ladoMaximo).let { bitmap ->
                ByteArrayOutputStream().use { salida ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, calidad, salida)
                    salida.toByteArray()
                }
            }
        }.getOrNull()

    /** Mantiene la proporcion; si ya es pequeña la deja igual. */
    fun reducir(original: Bitmap, ladoMaximo: Int = LADO_MAXIMO): Bitmap {
        val mayor = max(original.width, original.height)
        if (mayor <= ladoMaximo) return original
        val escala = ladoMaximo.toFloat() / mayor
        val ancho = (original.width * escala).roundToInt().coerceAtLeast(1)
        val alto = (original.height * escala).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(original, ancho, alto, true)
    }
}

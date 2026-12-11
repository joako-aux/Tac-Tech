package cl.duoc.serviciotecnico.domain.model

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Distancia entre dos puntos GPS con la formula de Haversine (la Tierra como esfera).
 * Kotlin puro: no depende de Android, por eso se prueba con JUnit.
 *
 * La usa el Inspector de area: compara SU ubicacion en terreno con la ubicacion que
 * quedo guardada en el reporte del tecnico (donde se tomo la foto de evidencia).
 */
object Distancia {

    /** Radio medio de la Tierra en metros. */
    private const val RADIO_TIERRA = 6_371_000.0

    /**
     * Hasta esta distancia se considera que el inspector esta en el mismo lugar que el tecnico.
     * 50 m cubre el error normal del GPS de un telefono (5 a 20 m) y el tamaño de un edificio.
     */
    const val COINCIDE_METROS = 50.0

    fun coincide(metros: Double): Boolean = metros <= COINCIDE_METROS

    /** Indicador para el inspector: si la ubicacion coincide o a cuanto esta del punto del tecnico. */
    fun proximidad(metros: Double): String =
        if (coincide(metros)) "Ubicacion coincide con la del tecnico (${texto(metros)})"
        else "A ${texto(metros)} del punto donde el tecnico tomo su foto"

    fun metrosEntre(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * RADIO_TIERRA * asin(sqrt(a))
    }

    /** "35 m" bajo un kilometro; "1,2 km" desde un kilometro. */
    fun texto(metros: Double): String =
        if (metros < 1_000) "${metros.roundToInt()} m"
        else "%.1f km".format(metros / 1_000).replace('.', ',')
}

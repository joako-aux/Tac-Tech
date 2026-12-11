package cl.duoc.serviciotecnico.util

import android.annotation.SuppressLint
import android.content.Context
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource

/**
 * Recurso nativo: ubicacion (GPS) con el FusedLocationProvider.
 *
 * Pide la posicion actual con alta precision y, si no llega una nueva, usa la ultima conocida.
 * Quien la llama debe haber verificado los permisos de ubicacion.
 */
object UbicacionActual {

    @SuppressLint("MissingPermission")
    fun obtener(context: Context, onUbicacion: (Double, Double) -> Unit, onFalla: () -> Unit) {
        val cliente = LocationServices.getFusedLocationProviderClient(context)
        cliente.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, CancellationTokenSource().token)
            .addOnSuccessListener { actual ->
                if (actual != null) {
                    onUbicacion(actual.latitude, actual.longitude)
                } else {
                    cliente.lastLocation
                        .addOnSuccessListener { ultima ->
                            if (ultima != null) onUbicacion(ultima.latitude, ultima.longitude) else onFalla()
                        }
                        .addOnFailureListener { onFalla() }
                }
            }
            .addOnFailureListener { onFalla() }
    }
}

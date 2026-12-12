package cl.duoc.serviciotecnico.ui.components

import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cl.duoc.serviciotecnico.util.ArchivosDeFoto
import cl.duoc.serviciotecnico.util.Permisos
import cl.duoc.serviciotecnico.util.UbicacionActual

/** Permisos que necesita la evidencia: camara + ubicacion (precisa o aproximada). */
private val PERMISOS_EVIDENCIA = arrayOf(
    Manifest.permission.CAMERA,
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION
)

/**
 * Recursos nativos camara + GPS en un solo paso.
 *
 * No existe un boton aparte para la ubicacion: al tomar la foto se obtienen en ese mismo
 * instante la latitud y la longitud, y se entregan junto con la foto. Si el GPS no responde,
 * la foto se descarta para que nunca quede una evidencia sin coordenadas.
 */
@Composable
fun BotonDeFotoConUbicacion(
    onEvidencia: (foto: Uri, latitud: Double, longitud: Double) -> Unit,
    modifier: Modifier = Modifier,
    etiqueta: String = "Tomar fotografia",
    habilitado: Boolean = true
) {
    val context = LocalContext.current
    // Saveable: si la actividad se recrea mientras la camara esta abierta, la URI no se pierde
    var uriPendiente by rememberSaveable { mutableStateOf<Uri?>(null) }
    var ubicando by remember { mutableStateOf(false) }
    var mensaje by remember { mutableStateOf<String?>(null) }
    var permisoDenegado by rememberSaveable { mutableStateOf(false) }

    val camara = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { exito ->
        val uri = uriPendiente
        uriPendiente = null
        if (uri == null) return@rememberLauncherForActivityResult
        if (!exito) {
            ArchivosDeFoto.eliminar(context, uri)
            return@rememberLauncherForActivityResult
        }
        // Foto tomada: en este mismo momento se registra donde se tomo
        ubicando = true
        UbicacionActual.obtener(
            context,
            onUbicacion = { latitud, longitud ->
                ubicando = false
                onEvidencia(uri, latitud, longitud)
            },
            onFalla = {
                ubicando = false
                ArchivosDeFoto.eliminar(context, uri)
                mensaje = "No se pudo obtener tu ubicacion y la foto no se guardo. Activa el GPS e intentalo de nuevo."
            }
        )
    }

    fun abrirCamara() {
        mensaje = null
        val uri = ArchivosDeFoto.uriDeArchivo(context, ArchivosDeFoto.crearArchivo(context))
        uriPendiente = uri
        camara.launch(uri)
    }

    fun tienePermisos(): Boolean =
        Permisos.concedido(context, Manifest.permission.CAMERA) &&
            (Permisos.concedido(context, Manifest.permission.ACCESS_FINE_LOCATION) ||
                Permisos.concedido(context, Manifest.permission.ACCESS_COARSE_LOCATION))

    val solicitarPermisos = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        if (tienePermisos()) abrirCamara() else permisoDenegado = true
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FilledTonalButton(
            onClick = { if (tienePermisos()) abrirCamara() else solicitarPermisos.launch(PERMISOS_EVIDENCIA) },
            enabled = habilitado && !ubicando,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (ubicando) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Icon(Icons.Outlined.AddAPhoto, contentDescription = null)
            }
            Spacer(Modifier.width(8.dp))
            Text(if (ubicando) "Registrando ubicacion de la foto..." else etiqueta)
        }
        Text(
            "La ubicacion GPS se registra automaticamente al tomar la foto",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        AnimatedVisibility(
            visible = mensaje != null,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Text(mensaje.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }

    if (permisoDenegado) {
        DialogoPermisoDenegado(
            titulo = "Permisos de camara y ubicacion",
            explicacion = "La evidencia necesita la foto y el lugar exacto donde se tomo. " +
                "Activa la camara y la ubicacion para continuar.",
            onCerrar = { permisoDenegado = false }
        )
    }
}

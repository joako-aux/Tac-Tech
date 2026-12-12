package cl.duoc.serviciotecnico.ui.components

import cl.duoc.serviciotecnico.ui.viewmodel.urlFotoPerfil
import androidx.compose.ui.graphics.vector.ImageVector
import android.Manifest
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import cl.duoc.serviciotecnico.util.ArchivosDeFoto
import cl.duoc.serviciotecnico.util.FotoPerfil
import cl.duoc.serviciotecnico.util.Permisos
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Avatar de "Mi perfil" con camara, galeria y quitar. La imagen se reduce y comprime aqui
 * (fuera del hilo principal) y se entrega como JPEG listo para subir.
 */
@Composable
fun FotoDePerfil(
    urlFoto: String?,
    iniciales: String,
    subiendo: Boolean,
    onFoto: (ByteArray?) -> Unit,
    onQuitar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uriPendiente by rememberSaveable { mutableStateOf<Uri?>(null) }

    fun procesar(uri: Uri, borrarDespues: Boolean) {
        scope.launch {
            val jpeg = withContext(Dispatchers.IO) { FotoPerfil.comprimir(context, uri) }
            if (borrarDespues) ArchivosDeFoto.eliminar(context, uri)
            onFoto(jpeg)
        }
    }

    val camara = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { exito ->
        val uri = uriPendiente ?: return@rememberLauncherForActivityResult
        uriPendiente = null
        if (exito) procesar(uri, borrarDespues = true) else ArchivosDeFoto.eliminar(context, uri)
    }

    fun abrirCamara() {
        val uri = ArchivosDeFoto.uriDeArchivo(context, ArchivosDeFoto.crearArchivo(context))
        uriPendiente = uri
        camara.launch(uri)
    }

    val permisoCamara = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
        if (concedido) abrirCamara()
    }

    // Selector de fotos del sistema: no necesita permiso de almacenamiento
    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) procesar(uri, borrarDespues = false)
    }

    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(112.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .semantics { contentDescription = "Foto de perfil" },
            contentAlignment = Alignment.Center
        ) {
            Text(iniciales.ifBlank { "?" }, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            if (urlFoto != null) {
                AsyncImage(
                    model = urlFoto,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(112.dp).clip(CircleShape)
                )
            }
            if (subiendo) CircularProgressIndicator(Modifier.size(112.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(
                onClick = {
                    if (Permisos.concedido(context, Manifest.permission.CAMERA)) abrirCamara()
                    else permisoCamara.launch(Manifest.permission.CAMERA)
                },
                enabled = !subiendo
            ) {
                Icon(Icons.Outlined.PhotoCamera, contentDescription = null)
                Text(" Camara")
            }
            TextButton(
                onClick = { galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                enabled = !subiendo
            ) {
                Icon(Icons.Outlined.PhotoLibrary, contentDescription = null)
                Text(" Galeria")
            }
            if (urlFoto != null) {
                TextButton(onClick = onQuitar, enabled = !subiendo) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null)
                    Text(" Quitar")
                }
            }
        }
    }
}

/**
 * Avatar de un usuario en las listas del administrador: su foto de perfil si tiene una
 * (guardada en el servidor), o el icono de su rol si no. Asi el administrador ve quien es quien.
 */
@Composable
fun AvatarUsuario(
    nombre: String,
    correo: String,
    fotoActualizada: String?,
    icono: ImageVector,
    modifier: Modifier = Modifier
) {
    Box(modifier.size(44.dp), contentAlignment = Alignment.Center) {
        if (fotoActualizada == null) {
            IconoCircular(icono)
        } else {
            AsyncImage(
                model = urlFotoPerfil(correo, fotoActualizada),
                contentDescription = "Foto de $nombre",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
            )
        }
    }
}

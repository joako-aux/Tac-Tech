package cl.duoc.serviciotecnico.ui.screens

import cl.duoc.serviciotecnico.ui.components.AvatarUsuario
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cl.duoc.serviciotecnico.data.remote.dto.UsuarioDto
import cl.duoc.serviciotecnico.domain.model.Rol
import cl.duoc.serviciotecnico.ui.components.BarraSuperior
import cl.duoc.serviciotecnico.ui.components.EstadoVacio
import cl.duoc.serviciotecnico.ui.viewmodel.SolicitudesCuentaViewModel

/** Cuentas pedidas desde el registro publico, a la espera de que un administrador las apruebe. */
@Composable
fun SolicitudesCuentaScreen(
    onVolver: () -> Unit,
    vm: SolicitudesCuentaViewModel = viewModel(factory = SolicitudesCuentaViewModel.Factory)
) {
    val estado by vm.estado.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var porRechazar by remember { mutableStateOf<UsuarioDto?>(null) }

    LaunchedEffect(estado.mensaje) {
        estado.mensaje?.let {
            snackbar.showSnackbar(it)
            vm.mensajeMostrado()
        }
    }

    Scaffold(
        topBar = {
            BarraSuperior("Solicitudes de cuenta", subtitulo = "${estado.solicitudes.size} pendientes", onVolver = onVolver)
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { relleno ->
        Box(Modifier.fillMaxSize().padding(relleno)) {
            when {
                estado.cargando -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                estado.error != null -> EstadoVacio(
                    icono = Icons.Outlined.CloudOff,
                    titulo = "No se pudo cargar",
                    mensaje = estado.error.orEmpty()
                ) { Button(onClick = vm::cargar) { Text("Reintentar") } }
                estado.solicitudes.isEmpty() -> EstadoVacio(
                    icono = Icons.Outlined.HowToReg,
                    titulo = "Sin solicitudes",
                    mensaje = "Cuando alguien pida una cuenta desde el inicio de sesion aparecera aqui."
                )
                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(estado.solicitudes, key = { it.id ?: it.correo }) { s ->
                        TarjetaSolicitud(
                            solicitud = s,
                            procesando = estado.procesando == s.id,
                            onAprobar = { vm.aprobar(s) },
                            onRechazar = { porRechazar = s },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }

    porRechazar?.let { s ->
        AlertDialog(
            onDismissRequest = { porRechazar = null },
            icon = { Icon(Icons.Outlined.PersonRemove, contentDescription = null) },
            title = { Text("Rechazar solicitud") },
            text = { Text("¿Rechazar la cuenta de ${s.nombre}? La solicitud se borra y podra volver a pedirla.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.rechazar(s)
                    porRechazar = null
                }) { Text("Rechazar") }
            },
            dismissButton = { TextButton(onClick = { porRechazar = null }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun TarjetaSolicitud(
    solicitud: UsuarioDto,
    procesando: Boolean,
    onAprobar: () -> Unit,
    onRechazar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rol = Rol.entries.firstOrNull { it.name == solicitud.rol }
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarUsuario(solicitud.nombre, solicitud.correo, solicitud.fotoActualizada, iconoDeRol(solicitud.rol))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(solicitud.nombre, style = MaterialTheme.typography.titleSmall)
                    Text(solicitud.correo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        listOfNotNull("Pide: ${rol?.etiqueta ?: solicitud.rol}", solicitud.empresaNombre).joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onRechazar, enabled = !procesando, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.Close, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Rechazar")
                }
                Button(onClick = onAprobar, enabled = !procesando, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.Check, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Aprobar")
                }
            }
        }
    }
}

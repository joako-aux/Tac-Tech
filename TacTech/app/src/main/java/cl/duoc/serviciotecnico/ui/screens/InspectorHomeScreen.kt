package cl.duoc.serviciotecnico.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Engineering
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.LocationOff
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cl.duoc.serviciotecnico.ui.components.BannerConexion
import cl.duoc.serviciotecnico.ui.components.BarraSuperior
import cl.duoc.serviciotecnico.ui.components.EtiquetaEstado
import cl.duoc.serviciotecnico.ui.components.Contador
import cl.duoc.serviciotecnico.ui.components.IconoCircular
import cl.duoc.serviciotecnico.ui.components.TarjetaInspeccion
import cl.duoc.serviciotecnico.ui.theme.EstadoCancelado
import cl.duoc.serviciotecnico.ui.theme.EstadoCoordinando
import cl.duoc.serviciotecnico.ui.theme.Exito
import cl.duoc.serviciotecnico.ui.viewmodel.InspectorViewModel
import cl.duoc.serviciotecnico.ui.viewmodel.PestanaInspector
import cl.duoc.serviciotecnico.ui.viewmodel.TicketParaInspeccionar
import java.time.format.DateTimeFormatter

private val formatoFecha = DateTimeFormatter.ofPattern("dd-MM-yyyy · HH:mm")

/**
 * Panel del Inspector de area: encargos del administrador, todos los tickets aun sin
 * inspeccion (para elegir libremente cual fiscalizar, este como este el trabajo del tecnico)
 * y sus inspecciones realizadas.
 */
@Composable
fun InspectorHomeScreen(
    onInspeccionar: (ticketId: String?, encargoId: String?) -> Unit,
    onAbrirInspeccion: (String) -> Unit,
    onSesionCerrada: () -> Unit,
    onPerfil: () -> Unit = {},
    vm: InspectorViewModel = viewModel(factory = InspectorViewModel.Factory)
) {
    val estado by vm.estado.collectAsStateWithLifecycle()
    var confirmarSalida by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = {
            BarraSuperior(
                titulo = "Panel inspector",
                subtitulo = estado.usuario?.let { "${it.nombre} · ${it.rol.etiqueta}" },
                acciones = {
                    IconButton(onClick = onPerfil) {
                        Icon(Icons.Outlined.AccountCircle, contentDescription = "Mi perfil")
                    }
                    IconButton(onClick = { confirmarSalida = true }) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Cerrar sesion")
                    }
                }
            )
        }
    ) { relleno ->
        if (estado.cargando) {
            Box(Modifier.fillMaxSize().padding(relleno), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(relleno),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "conexion") { BannerConexion(estado.sync, onSincronizar = vm::sincronizarAhora) }

            item(key = "resumen") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Contador("Encargos", estado.encargos.size, EstadoCoordinando, Modifier.weight(1f)) {
                        vm.elegirPestana(PestanaInspector.ENCARGOS)
                    }
                    Contador("Realizadas", estado.realizadas.size, Exito, Modifier.weight(1f)) {
                        vm.elegirPestana(PestanaInspector.REALIZADAS)
                    }
                    Contador("No conformes", estado.noConformes, EstadoCancelado, Modifier.weight(1f)) {
                        vm.elegirPestana(PestanaInspector.REALIZADAS)
                    }
                }
            }

            item(key = "pestanas") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PestanaInspector.entries) { p ->
                        FilterChip(
                            selected = estado.pestana == p,
                            onClick = { vm.elegirPestana(p) },
                            label = { Text("${p.etiqueta} (${estado.cantidad(p)})") }
                        )
                    }
                }
            }

            when (estado.pestana) {
                PestanaInspector.ENCARGOS -> {
                    if (estado.encargos.isEmpty()) {
                        item(key = "sinEncargos") { MensajeLista("No tienes encargos del administrador. Puedes fiscalizar cualquier ticket desde Tickets.") }
                    }
                    items(estado.encargos, key = { it.inspeccion.id }) { e ->
                        TarjetaInspeccion(e.inspeccion, e.ticket, onClick = { onInspeccionar(null, e.inspeccion.id) })
                    }
                }

                PestanaInspector.TICKETS -> {
                    if (estado.tickets.isEmpty()) {
                        item(key = "sinTickets") { MensajeLista("No hay tickets pendientes de fiscalizar.") }
                    }
                    items(estado.tickets, key = { it.ticket.id }) { t ->
                        TarjetaTicketParaInspeccionar(t, onClick = { onInspeccionar(t.ticket.id, null) })
                    }
                }

                PestanaInspector.REALIZADAS -> {
                    if (estado.realizadas.isEmpty()) {
                        item(key = "sinRealizadas") { MensajeLista("Aun no realizas inspecciones.") }
                    }
                    items(estado.realizadas, key = { it.inspeccion.id }) { e ->
                        TarjetaInspeccion(e.inspeccion, e.ticket, onClick = { onAbrirInspeccion(e.inspeccion.id) })
                    }
                }
            }
        }
    }

    if (confirmarSalida) {
        AlertDialog(
            onDismissRequest = { confirmarSalida = false },
            icon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null) },
            title = { Text("Cerrar sesion") },
            text = { Text("Tus inspecciones quedan guardadas en el telefono. ¿Quieres salir?") },
            confirmButton = {
                TextButton(onClick = {
                    confirmarSalida = false
                    vm.cerrarSesion(onSesionCerrada)
                }) { Text("Salir") }
            },
            dismissButton = {
                TextButton(onClick = { confirmarSalida = false }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun MensajeLista(texto: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 24.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.Inbox, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(10.dp))
        Text(texto, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Ticket que el inspector puede elegir para una visita imprevista, con su ultimo reporte (si hay). */
@Composable
private fun TarjetaTicketParaInspeccionar(t: TicketParaInspeccionar, onClick: () -> Unit) {
    val reporte = t.ultimoReporte
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            IconoCircular(Icons.Outlined.Receipt)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Ticket N° ${t.ticket.numero} · ${t.ticket.titulo}", style = MaterialTheme.typography.titleSmall)
                Text(t.ticket.cliente, style = MaterialTheme.typography.bodySmall)
                EtiquetaEstado(t.ticket.estado)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Engineering, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(4.dp))
                    Text(
                        reporte?.let { "Ultimo reporte N° ${it.numero} · ${it.tecnico} · ${it.fecha.format(formatoFecha)}" }
                            ?: "El tecnico aun no emite reporte",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                if (t.reporteConGps) Icons.Outlined.LocationOn else Icons.Outlined.LocationOff,
                contentDescription = if (t.reporteConGps) "Reporte con GPS" else "Sin GPS del tecnico",
                tint = if (t.reporteConGps) Exito else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

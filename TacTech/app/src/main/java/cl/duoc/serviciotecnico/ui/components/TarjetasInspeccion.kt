package cl.duoc.serviciotecnico.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import cl.duoc.serviciotecnico.data.local.entity.Inspeccion
import cl.duoc.serviciotecnico.data.local.entity.Ticket
import cl.duoc.serviciotecnico.domain.model.Distancia
import cl.duoc.serviciotecnico.domain.model.ResultadoInspeccion
import cl.duoc.serviciotecnico.ui.theme.EstadoCancelado
import cl.duoc.serviciotecnico.ui.theme.EstadoCoordinando
import cl.duoc.serviciotecnico.ui.theme.EstadoTransito
import cl.duoc.serviciotecnico.ui.theme.Exito
import java.time.format.DateTimeFormatter

private val formatoFecha = DateTimeFormatter.ofPattern("dd-MM-yyyy · HH:mm")

/** Color de cada resultado: verde conforme, rojo no conforme, morado si aun esta asignada. */
fun colorDeInspeccion(inspeccion: Inspeccion): Color = when (inspeccion.resultado) {
    ResultadoInspeccion.CONFORME -> Exito
    ResultadoInspeccion.NO_CONFORME -> EstadoCancelado
    null -> EstadoCoordinando
}

/** "Conforme", "No conforme" o "Asignada". */
fun textoDeInspeccion(inspeccion: Inspeccion): String = inspeccion.resultado?.etiqueta ?: inspeccion.estado.etiqueta

/** Etiqueta de color con el resultado de la inspeccion. */
@Composable
fun EtiquetaInspeccion(inspeccion: Inspeccion, modifier: Modifier = Modifier) {
    val color = colorDeInspeccion(inspeccion)
    Surface(color = color.copy(alpha = 0.14f), shape = MaterialTheme.shapes.small, modifier = modifier) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                when (inspeccion.resultado) {
                    ResultadoInspeccion.CONFORME -> Icons.Outlined.CheckCircle
                    ResultadoInspeccion.NO_CONFORME -> Icons.Outlined.ReportProblem
                    null -> Icons.Outlined.Schedule
                },
                contentDescription = null,
                tint = color
            )
            Spacer(Modifier.width(6.dp))
            Text(textoDeInspeccion(inspeccion), color = color, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Distancia entre el inspector y el lugar del reporte, o el motivo de por que no hay. */
fun textoDistancia(inspeccion: Inspeccion): String {
    val metros = inspeccion.distanciaMetros
    return when {
        metros != null -> Distancia.proximidad(metros)
        inspeccion.realizada -> "Sin reporte con GPS para comparar"
        else -> "Pendiente de visita"
    }
}

/**
 * Indicador de proximidad: verde si la ubicacion del inspector coincide con la del tecnico
 * (hasta [Distancia.COINCIDE_METROS]), naranjo con los metros de diferencia si no.
 */
@Composable
fun IndicadorProximidad(metros: Double?, modifier: Modifier = Modifier) {
    val coincide = metros != null && Distancia.coincide(metros)
    val color = when {
        metros == null -> MaterialTheme.colorScheme.onSurfaceVariant
        coincide -> Exito
        else -> EstadoTransito
    }
    Surface(color = color.copy(alpha = 0.12f), shape = MaterialTheme.shapes.small, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                when {
                    metros == null -> Icons.Outlined.Straighten
                    coincide -> Icons.Outlined.CheckCircle
                    else -> Icons.Outlined.Warning
                },
                contentDescription = null,
                tint = color
            )
            Spacer(Modifier.width(10.dp))
            Text(
                metros?.let { Distancia.proximidad(it) } ?: "Sin coordenadas del tecnico para comparar",
                style = MaterialTheme.typography.titleSmall,
                color = color
            )
        }
    }
}

/** Tarjeta de una inspeccion en los listados del inspector y del administrador. */
@Composable
fun TarjetaInspeccion(inspeccion: Inspeccion, ticket: Ticket?, onClick: () -> Unit, mostrarInspector: Boolean = false) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconoCircular(Icons.Outlined.Policy)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        ticket?.let { "Ticket N° ${it.numero} · ${it.titulo}" } ?: "Ticket por sincronizar",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        ticket?.cliente.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                EtiquetaInspeccion(inspeccion)
            }
            inspeccion.motivo?.let {
                Text("Motivo: $it", style = MaterialTheme.typography.bodySmall)
            }
            if (mostrarInspector) {
                Text("Inspector: ${inspeccion.inspectorNombre}", style = MaterialTheme.typography.bodySmall)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Straighten, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(6.dp))
                Text(textoDistancia(inspeccion), style = MaterialTheme.typography.bodySmall)
            }
            Text(
                (inspeccion.fechaInspeccion ?: inspeccion.fechaAsignacion).format(formatoFecha),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

package cl.duoc.serviciotecnico.ui.screens

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Engineering
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cl.duoc.serviciotecnico.ui.components.BarraSuperior
import cl.duoc.serviciotecnico.ui.components.EstadoVacio
import cl.duoc.serviciotecnico.ui.components.EtiquetaInspeccion
import cl.duoc.serviciotecnico.ui.components.FilaDato
import cl.duoc.serviciotecnico.ui.components.GaleriaDeFotos
import cl.duoc.serviciotecnico.ui.components.IndicadorProximidad
import cl.duoc.serviciotecnico.ui.components.TarjetaSeccion
import cl.duoc.serviciotecnico.ui.components.textoDistancia
import cl.duoc.serviciotecnico.ui.viewmodel.DetalleInspeccionViewModel
import java.time.format.DateTimeFormatter

private val formatoFecha = DateTimeFormatter.ofPattern("dd-MM-yyyy · HH:mm")

/** Detalle de una inspeccion: resultado, distancia, ubicacion del inspector, comentario y foto. */
@Composable
fun DetalleInspeccionScreen(
    inspeccionId: String,
    onVolver: () -> Unit,
    vm: DetalleInspeccionViewModel = viewModel(factory = DetalleInspeccionViewModel.factory(inspeccionId))
) {
    val estado by vm.estado.collectAsStateWithLifecycle()
    val inspeccion = estado.inspeccion

    Scaffold(
        topBar = {
            BarraSuperior(
                titulo = "Inspeccion",
                subtitulo = estado.ticket?.let { "Ticket N° ${it.numero} · ${it.cliente}" },
                onVolver = onVolver
            )
        }
    ) { relleno ->
        when {
            estado.cargando -> Box(Modifier.fillMaxSize().padding(relleno), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            inspeccion == null -> Box(Modifier.fillMaxSize().padding(relleno)) {
                EstadoVacio(Icons.Outlined.SearchOff, "No se encontro la inspeccion", "Sincroniza e intenta de nuevo.")
            }

            else -> Column(
                modifier = Modifier.fillMaxSize().padding(relleno).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                TarjetaSeccion(titulo = "Resultado", icono = Icons.Outlined.Policy) {
                    EtiquetaInspeccion(inspeccion)
                    FilaDato(Icons.Outlined.Engineering, "Inspector", "${inspeccion.inspectorNombre} · ${inspeccion.inspectorCorreo}")
                    inspeccion.asignadaPor?.let { FilaDato(Icons.Outlined.AdminPanelSettings, "Encargada por", it) }
                    inspeccion.motivo?.let { FilaDato(Icons.Outlined.ReportProblem, "Motivo del encargo", it) }
                    inspeccion.fechaInspeccion?.let { FilaDato(Icons.Outlined.Event, "Fecha de la visita", it.format(formatoFecha)) }
                    inspeccion.comentario?.let { FilaDato(Icons.Outlined.ChatBubbleOutline, "Comentario", it) }
                }

                TarjetaSeccion(titulo = "Ubicacion", icono = Icons.Outlined.LocationOn) {
                    if (inspeccion.realizada) {
                        // Coincide (hasta 50 m) o a cuantos metros del punto donde el tecnico tomo su foto
                        IndicadorProximidad(inspeccion.distanciaMetros)
                    } else {
                        FilaDato(Icons.Outlined.Straighten, "Distancia", textoDistancia(inspeccion))
                    }
                    if (inspeccion.latitud != null && inspeccion.longitud != null) {
                        FilaDato(
                            Icons.Outlined.LocationOn,
                            "Donde estaba el inspector",
                            "Lat %.5f · Lon %.5f".format(inspeccion.latitud, inspeccion.longitud)
                        )
                    }
                    estado.guia?.let { guia ->
                        FilaDato(Icons.Outlined.Receipt, "Reporte comparado", "N° ${guia.numero} · ${guia.tecnico}")
                        FilaDato(Icons.Outlined.Place, "Direccion del reporte", guia.direccion)
                    }
                }

                inspeccion.fotoUri?.let { foto ->
                    TarjetaSeccion(titulo = "Foto del inspector", icono = Icons.Outlined.PhotoCamera) {
                        GaleriaDeFotos(fotos = listOf(Uri.parse(foto)), idsRemotos = listOf(inspeccion.id))
                    }
                }
            }
        }
    }
}

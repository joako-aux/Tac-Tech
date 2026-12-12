package cl.duoc.serviciotecnico.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cl.duoc.serviciotecnico.ui.components.BannerConexion
import cl.duoc.serviciotecnico.ui.components.BarraSuperior
import cl.duoc.serviciotecnico.ui.components.EstadoVacio
import cl.duoc.serviciotecnico.ui.components.TarjetaInspeccion
import cl.duoc.serviciotecnico.ui.viewmodel.FiltroInspeccion
import cl.duoc.serviciotecnico.ui.viewmodel.InspeccionesAdminViewModel

/**
 * Todas las inspecciones para el administrador: quien fiscalizo, el resultado y la
 * distancia al lugar del reporte. Con ella tambien controla que el inspector fue al lugar.
 */
@Composable
fun InspeccionesAdminScreen(
    onVolver: () -> Unit,
    onAsignar: () -> Unit,
    onAbrirInspeccion: (String) -> Unit,
    vm: InspeccionesAdminViewModel = viewModel(factory = InspeccionesAdminViewModel.Factory)
) {
    val estado by vm.estado.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { BarraSuperior("Inspecciones", subtitulo = "Fiscalizacion en terreno", onVolver = onVolver) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAsignar,
                icon = { Icon(Icons.Outlined.Policy, contentDescription = null) },
                text = { Text("Encargar inspeccion") }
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "conexion") { BannerConexion(estado.sync, onSincronizar = vm::sincronizarAhora) }
            item(key = "filtros") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(FiltroInspeccion.entries) { f ->
                        FilterChip(
                            selected = estado.filtro == f,
                            onClick = { vm.elegirFiltro(f) },
                            label = { Text("${f.etiqueta} (${estado.cantidad(f)})") }
                        )
                    }
                }
            }
            if (estado.visibles.isEmpty()) {
                item(key = "vacio") {
                    EstadoVacio(
                        icono = Icons.Outlined.Policy,
                        titulo = "Sin inspecciones",
                        mensaje = "Encarga una inspeccion o espera a que los inspectores registren sus visitas."
                    )
                }
            }
            items(estado.visibles, key = { it.inspeccion.id }) { e ->
                TarjetaInspeccion(
                    inspeccion = e.inspeccion,
                    ticket = e.ticket,
                    onClick = { onAbrirInspeccion(e.inspeccion.id) },
                    mostrarInspector = true
                )
            }
        }
    }
}

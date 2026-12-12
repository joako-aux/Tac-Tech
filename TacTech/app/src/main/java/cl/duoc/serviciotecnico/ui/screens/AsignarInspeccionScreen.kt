package cl.duoc.serviciotecnico.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cl.duoc.serviciotecnico.domain.validation.CampoAsignacion
import cl.duoc.serviciotecnico.ui.components.BarraSuperior
import cl.duoc.serviciotecnico.ui.components.BotonGuardar
import cl.duoc.serviciotecnico.ui.components.CampoTextoValidado
import cl.duoc.serviciotecnico.ui.components.SelectorDesplegable
import cl.duoc.serviciotecnico.ui.components.TarjetaSeccion
import cl.duoc.serviciotecnico.ui.viewmodel.AsignarInspeccionViewModel

/** El administrador encarga una inspeccion ante una urgencia o un reclamo del cliente. */
@Composable
fun AsignarInspeccionScreen(
    onVolver: () -> Unit,
    vm: AsignarInspeccionViewModel = viewModel(factory = AsignarInspeccionViewModel.Factory)
) {
    val estado by vm.estado.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val habilitado = !estado.guardando

    LaunchedEffect(estado.guardado) { if (estado.guardado) onVolver() }
    LaunchedEffect(estado.mensaje) {
        estado.mensaje?.let {
            snackbar.showSnackbar(it)
            vm.mensajeMostrado()
        }
    }

    Scaffold(
        topBar = { BarraSuperior("Encargar inspeccion", subtitulo = "Urgencias o reclamos de clientes", onVolver = onVolver) },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { relleno ->
        Column(
            modifier = Modifier.fillMaxSize().padding(relleno).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (estado.cargando) LinearProgressIndicator(Modifier.fillMaxWidth())

            TarjetaSeccion(titulo = "Que fiscalizar", icono = Icons.Outlined.Receipt) {
                SelectorDesplegable(
                    etiqueta = "Ticket *",
                    opciones = estado.tickets,
                    seleccionado = estado.ticket,
                    textoDe = { "N° ${it.numero} · ${it.titulo} · ${it.cliente}" },
                    onSeleccionar = vm::elegirTicket,
                    icono = Icons.Outlined.Receipt,
                    error = estado.error(CampoAsignacion.TICKET),
                    habilitado = habilitado,
                    textoVacio = "No hay tickets sin inspeccion. Cada ticket se inspecciona una sola vez."
                )
            }

            TarjetaSeccion(titulo = "Quien fiscaliza", icono = Icons.Outlined.Policy) {
                SelectorDesplegable(
                    etiqueta = "Inspector de area *",
                    opciones = estado.inspectores,
                    seleccionado = estado.inspector,
                    textoDe = { "${it.nombre} · ${it.correo}" },
                    onSeleccionar = vm::elegirInspector,
                    icono = Icons.Outlined.Policy,
                    error = estado.error(CampoAsignacion.INSPECTOR),
                    habilitado = habilitado,
                    textoVacio = "No hay inspectores activos. Crealos en Usuarios."
                )
                estado.errorInspectores?.let { error ->
                    Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = vm::cargarInspectores) { Text("Reintentar") }
                }
                CampoTextoValidado(
                    valor = estado.motivo,
                    onValorCambia = vm::cambiarMotivo,
                    etiqueta = "Motivo del encargo",
                    icono = Icons.Outlined.ChatBubbleOutline,
                    obligatorio = true,
                    lineasMaximas = 3,
                    largoMaximo = 300,
                    accionDelTeclado = ImeAction.Done,
                    ayuda = "Ej: el cliente reclama que el equipo sigue sin enfriar",
                    error = estado.error(CampoAsignacion.MOTIVO),
                    valido = estado.valido(CampoAsignacion.MOTIVO),
                    habilitado = habilitado
                )
            }

            BotonGuardar(onClick = vm::guardar, texto = "Encargar inspeccion", icono = Icons.Outlined.Policy, guardando = estado.guardando)
        }
    }
}

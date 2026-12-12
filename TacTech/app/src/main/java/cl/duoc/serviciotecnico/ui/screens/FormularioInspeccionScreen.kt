package cl.duoc.serviciotecnico.ui.screens

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Engineering
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cl.duoc.serviciotecnico.domain.model.ResultadoInspeccion
import cl.duoc.serviciotecnico.domain.validation.CampoInspeccion
import cl.duoc.serviciotecnico.ui.components.BarraSuperior
import cl.duoc.serviciotecnico.ui.components.BotonDeFotoConUbicacion
import cl.duoc.serviciotecnico.ui.components.BotonGuardar
import cl.duoc.serviciotecnico.ui.components.CampoTextoValidado
import cl.duoc.serviciotecnico.ui.components.EstadoVacio
import cl.duoc.serviciotecnico.ui.components.FilaDato
import cl.duoc.serviciotecnico.ui.components.GaleriaDeFotos
import cl.duoc.serviciotecnico.ui.components.IndicadorProximidad
import cl.duoc.serviciotecnico.ui.components.TarjetaSeccion
import cl.duoc.serviciotecnico.ui.viewmodel.FormularioInspeccionViewModel
import cl.duoc.serviciotecnico.util.ArchivosDeFoto
import java.time.format.DateTimeFormatter

private val formatoFecha = DateTimeFormatter.ofPattern("dd-MM-yyyy · HH:mm")

/**
 * Inspeccion en terreno. Usa los dos recursos nativos: el GPS (ubicacion actual del
 * inspector, comparada con la del reporte del tecnico) y la camara (foto de la visita).
 */
@Composable
fun FormularioInspeccionScreen(
    ticketId: String?,
    encargoId: String?,
    onVolver: () -> Unit,
    vm: FormularioInspeccionViewModel = viewModel(factory = FormularioInspeccionViewModel.factory(ticketId, encargoId))
) {
    val context = LocalContext.current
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
        topBar = {
            BarraSuperior(
                titulo = "Inspeccion en terreno",
                subtitulo = estado.ticket?.let { "Ticket N° ${it.numero} · ${it.cliente}" },
                onVolver = onVolver
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { relleno ->
        when {
            estado.cargando -> Box(Modifier.fillMaxSize().padding(relleno), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            estado.noEncontrado -> Box(Modifier.fillMaxSize().padding(relleno)) {
                EstadoVacio(Icons.Outlined.SearchOff, "No se encontro el trabajo", "Sincroniza e intenta de nuevo.")
            }

            else -> Column(
                modifier = Modifier.fillMaxSize().padding(relleno).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // ---------- Lo que se fiscaliza ----------
                TarjetaSeccion(titulo = "Trabajo a fiscalizar", icono = Icons.Outlined.Receipt) {
                    estado.encargo?.motivo?.let { FilaDato(Icons.Outlined.ReportProblem, "Encargo del administrador", it) }
                    estado.ticket?.let { t ->
                        FilaDato(Icons.Outlined.Receipt, "Ticket", "N° ${t.numero} · ${t.titulo}")
                        // Se puede fiscalizar en cualquier estado del trabajo del tecnico
                        FilaDato(Icons.Outlined.Event, "Estado del trabajo", t.estado.etiqueta)
                    }
                    val guia = estado.guia
                    if (guia == null) {
                        Text(
                            "El tecnico aun no emite reporte: la inspeccion se guardara sin distancia.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        FilaDato(Icons.Outlined.Receipt, "Reporte", "N° ${guia.numero} · ${guia.trabajoRealizado}")
                        FilaDato(Icons.Outlined.Engineering, "Tecnico", guia.tecnico)
                        FilaDato(Icons.Outlined.Event, "Fecha del reporte", guia.fecha.format(formatoFecha))
                        FilaDato(Icons.Outlined.Place, "Direccion informada", guia.direccion)
                        FilaDato(
                            Icons.Outlined.LocationOn,
                            "Ubicacion de la foto del tecnico",
                            if (estado.reporteConUbicacion) "Lat %.5f · Lon %.5f".format(guia.latitud, guia.longitud)
                            else "El reporte no tiene coordenadas"
                        )
                    }
                }

                // ---------- Recursos nativos: camara + GPS en un solo paso ----------
                TarjetaSeccion(
                    titulo = "Foto y ubicacion de la visita *",
                    icono = Icons.Outlined.PhotoCamera,
                    descripcion = "Al tomar la foto se registra tu ubicacion y se compara con la del tecnico"
                ) {
                    BotonDeFotoConUbicacion(
                        onEvidencia = { uri, latitud, longitud -> vm.agregarEvidencia(uri.toString(), latitud, longitud) },
                        etiqueta = if (estado.fotoUri == null) "Tomar fotografia" else "Tomar otra fotografia",
                        habilitado = habilitado,
                        modifier = Modifier.fillMaxWidth()
                    )
                    GaleriaDeFotos(
                        fotos = listOfNotNull(estado.fotoUri).map(Uri::parse),
                        onQuitarFoto = { uri ->
                            vm.quitarFoto()
                            ArchivosDeFoto.eliminar(context, uri)
                        }
                    )
                    MensajeEvidencia(estado.error(CampoInspeccion.FOTO))
                    AnimatedVisibility(
                        visible = estado.tieneUbicacion,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilaDato(
                                Icons.Outlined.LocationOn,
                                "Tu ubicacion al tomar la foto",
                                "Lat %.5f · Lon %.5f".format(estado.latitud ?: 0.0, estado.longitud ?: 0.0)
                            )
                            // Indicador: coincide (hasta 50 m) o a cuantos metros del punto del tecnico
                            IndicadorProximidad(estado.distanciaMetros)
                        }
                    }
                    MensajeEvidencia(estado.error(CampoInspeccion.UBICACION))
                }

                // ---------- Resultado ----------
                TarjetaSeccion(titulo = "Resultado de la inspeccion *", icono = Icons.Outlined.Policy) {
                    // Ninguno marcado al inicio: el inspector debe decidir conscientemente
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ResultadoInspeccion.entries.forEach { r ->
                            FilterChip(
                                selected = estado.resultado == r,
                                onClick = { vm.cambiarResultado(r) },
                                enabled = habilitado,
                                label = { Text(r.etiqueta) },
                                leadingIcon = {
                                    Icon(
                                        if (r == ResultadoInspeccion.CONFORME) Icons.Outlined.CheckCircle else Icons.Outlined.ReportProblem,
                                        contentDescription = null
                                    )
                                }
                            )
                        }
                    }
                    MensajeEvidencia(estado.error(CampoInspeccion.RESULTADO))
                    CampoTextoValidado(
                        valor = estado.comentario,
                        onValorCambia = vm::cambiarComentario,
                        etiqueta = "Comentario",
                        icono = Icons.Outlined.ChatBubbleOutline,
                        obligatorio = true,
                        lineasMaximas = 4,
                        largoMaximo = 500,
                        accionDelTeclado = ImeAction.Done,
                        ayuda = "Que encontraste en terreno",
                        error = estado.error(CampoInspeccion.COMENTARIO),
                        valido = estado.valido(CampoInspeccion.COMENTARIO),
                        habilitado = habilitado
                    )
                }

                BotonGuardar(onClick = vm::guardar, texto = "Guardar inspeccion", icono = Icons.Outlined.Policy, guardando = estado.guardando)
            }
        }
    }
}

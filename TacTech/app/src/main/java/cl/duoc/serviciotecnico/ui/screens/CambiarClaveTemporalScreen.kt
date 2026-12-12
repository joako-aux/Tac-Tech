package cl.duoc.serviciotecnico.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockReset
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cl.duoc.serviciotecnico.domain.model.Rol
import cl.duoc.serviciotecnico.domain.validation.CampoCambioClave
import cl.duoc.serviciotecnico.ui.components.BarraSuperior
import cl.duoc.serviciotecnico.ui.components.BotonGuardar
import cl.duoc.serviciotecnico.ui.components.CampoTextoValidado
import cl.duoc.serviciotecnico.ui.components.TarjetaSeccion
import cl.duoc.serviciotecnico.ui.viewmodel.CambiarClaveTemporalViewModel

/**
 * Obligatoria cuando el administrador creo o restablecio la cuenta: no hay boton "Volver",
 * solo se sale cambiando la clave o cerrando la sesion.
 */
@Composable
fun CambiarClaveTemporalScreen(
    onListo: (Rol) -> Unit,
    onSesionCerrada: () -> Unit,
    vm: CambiarClaveTemporalViewModel = viewModel(factory = CambiarClaveTemporalViewModel.Factory)
) {
    val estado by vm.estado.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val habilitado = !estado.guardando

    // El boton atras del telefono no salta este paso
    BackHandler { }
    LaunchedEffect(estado.listoParaRol) { estado.listoParaRol?.let(onListo) }
    LaunchedEffect(estado.mensaje) {
        estado.mensaje?.let {
            snackbar.showSnackbar(it)
            vm.mensajeMostrado()
        }
    }

    Scaffold(
        topBar = {
            BarraSuperior(
                titulo = "Crea tu contraseña",
                subtitulo = estado.nombre.ifBlank { null },
                acciones = {
                    IconButton(onClick = { vm.cerrarSesion(onSesionCerrada) }) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Cerrar sesion")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { relleno ->
        Column(
            modifier = Modifier.fillMaxSize().padding(relleno).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            TarjetaSeccion(
                titulo = "Tu contraseña es temporal",
                icono = Icons.Outlined.LockReset,
                descripcion = "La definio el administrador. Elige una propia que solo tu conozcas para continuar."
            ) {
                CampoTextoValidado(
                    valor = estado.temporal, onValorCambia = { vm.cambiarCampo(CampoCambioClave.TEMPORAL, it) },
                    etiqueta = "Contraseña temporal", icono = Icons.Outlined.Key, obligatorio = true,
                    esClave = true, tipoDeTeclado = KeyboardType.Password,
                    error = estado.error(CampoCambioClave.TEMPORAL), valido = estado.valido(CampoCambioClave.TEMPORAL),
                    habilitado = habilitado
                )
                CampoTextoValidado(
                    valor = estado.nueva, onValorCambia = { vm.cambiarCampo(CampoCambioClave.NUEVA, it) },
                    etiqueta = "Nueva contraseña", icono = Icons.Outlined.Lock, obligatorio = true,
                    esClave = true, tipoDeTeclado = KeyboardType.Password, ayuda = "Minimo 6 caracteres",
                    error = estado.error(CampoCambioClave.NUEVA), valido = estado.valido(CampoCambioClave.NUEVA),
                    habilitado = habilitado
                )
                CampoTextoValidado(
                    valor = estado.confirmacion, onValorCambia = { vm.cambiarCampo(CampoCambioClave.CONFIRMACION, it) },
                    etiqueta = "Repetir nueva contraseña", icono = Icons.Outlined.Lock, obligatorio = true,
                    esClave = true, tipoDeTeclado = KeyboardType.Password, accionDelTeclado = ImeAction.Done,
                    error = estado.error(CampoCambioClave.CONFIRMACION), valido = estado.valido(CampoCambioClave.CONFIRMACION),
                    habilitado = habilitado
                )
            }
            BotonGuardar(onClick = vm::guardar, texto = "Guardar y continuar", icono = Icons.Outlined.Lock, guardando = estado.guardando)
        }
    }
}

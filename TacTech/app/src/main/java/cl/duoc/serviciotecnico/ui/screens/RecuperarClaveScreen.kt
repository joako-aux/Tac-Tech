package cl.duoc.serviciotecnico.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import cl.duoc.serviciotecnico.domain.validation.CampoRecuperar
import cl.duoc.serviciotecnico.ui.components.BarraSuperior
import cl.duoc.serviciotecnico.ui.components.BotonGuardar
import cl.duoc.serviciotecnico.ui.components.CampoTextoValidado
import cl.duoc.serviciotecnico.ui.components.TarjetaSeccion
import cl.duoc.serviciotecnico.ui.viewmodel.RecuperarClaveViewModel

/**
 * Recuperar la contraseña en dos pasos: correo -> pregunta de seguridad + nueva clave.
 * El paso 2 aparece con una animacion cuando el servidor devuelve la pregunta.
 */
@Composable
fun RecuperarClaveScreen(
    onVolver: () -> Unit,
    onRecuperada: (String) -> Unit,
    vm: RecuperarClaveViewModel = viewModel(factory = RecuperarClaveViewModel.Factory)
) {
    val estado by vm.estado.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val habilitado = !estado.procesando

    LaunchedEffect(estado.recuperada) { if (estado.recuperada) onRecuperada(estado.correo) }
    LaunchedEffect(estado.mensaje) {
        estado.mensaje?.let {
            snackbar.showSnackbar(it)
            vm.mensajeMostrado()
        }
    }

    Scaffold(
        topBar = { BarraSuperior("Recuperar contraseña", onVolver = onVolver) },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { relleno ->
        Column(
            modifier = Modifier.fillMaxSize().padding(relleno).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            TarjetaSeccion(
                titulo = "Paso 1: tu cuenta",
                icono = Icons.Outlined.Email,
                descripcion = "Escribe el correo con el que ingresas"
            ) {
                CampoTextoValidado(
                    valor = estado.correo, onValorCambia = { vm.cambiarCampo(CampoRecuperar.CORREO, it) },
                    etiqueta = "Correo", icono = Icons.Outlined.Email, obligatorio = true, tipoDeTeclado = KeyboardType.Email,
                    error = estado.error(CampoRecuperar.CORREO), valido = estado.valido(CampoRecuperar.CORREO), habilitado = habilitado
                )
                if (!estado.enPasoDos) {
                    BotonGuardar(
                        onClick = vm::buscarPregunta, texto = "Buscar mi pregunta",
                        icono = Icons.Outlined.Search, guardando = estado.procesando
                    )
                }
            }

            AnimatedVisibility(
                visible = estado.enPasoDos,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    TarjetaSeccion(titulo = "Paso 2: responde y elige una nueva", icono = Icons.Outlined.QuestionAnswer) {
                        Text(estado.pregunta.orEmpty(), style = MaterialTheme.typography.titleSmall)
                        CampoTextoValidado(
                            valor = estado.respuesta, onValorCambia = { vm.cambiarCampo(CampoRecuperar.RESPUESTA, it) },
                            etiqueta = "Respuesta", icono = Icons.Outlined.Key, obligatorio = true,
                            error = estado.error(CampoRecuperar.RESPUESTA), valido = estado.valido(CampoRecuperar.RESPUESTA),
                            habilitado = habilitado
                        )
                        CampoTextoValidado(
                            valor = estado.clave, onValorCambia = { vm.cambiarCampo(CampoRecuperar.CLAVE, it) },
                            etiqueta = "Nueva contraseña", icono = Icons.Outlined.Lock, obligatorio = true,
                            esClave = true, tipoDeTeclado = KeyboardType.Password, ayuda = "Minimo 6 caracteres",
                            error = estado.error(CampoRecuperar.CLAVE), valido = estado.valido(CampoRecuperar.CLAVE),
                            habilitado = habilitado
                        )
                        CampoTextoValidado(
                            valor = estado.confirmacion, onValorCambia = { vm.cambiarCampo(CampoRecuperar.CONFIRMACION, it) },
                            etiqueta = "Repetir nueva contraseña", icono = Icons.Outlined.Lock, obligatorio = true,
                            esClave = true, tipoDeTeclado = KeyboardType.Password, accionDelTeclado = ImeAction.Done,
                            error = estado.error(CampoRecuperar.CONFIRMACION), valido = estado.valido(CampoRecuperar.CONFIRMACION),
                            habilitado = habilitado
                        )
                    }
                    BotonGuardar(onClick = vm::recuperar, texto = "Cambiar contraseña", icono = Icons.Outlined.Lock, guardando = estado.procesando)
                }
            }
        }
    }
}

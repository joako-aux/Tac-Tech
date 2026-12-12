package cl.duoc.serviciotecnico.ui.screens

import cl.duoc.serviciotecnico.ui.components.FotoDePerfil
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cl.duoc.serviciotecnico.domain.validation.CampoPerfil
import cl.duoc.serviciotecnico.ui.components.BarraSuperior
import cl.duoc.serviciotecnico.ui.components.BotonGuardar
import cl.duoc.serviciotecnico.ui.components.CampoTextoValidado
import cl.duoc.serviciotecnico.ui.components.FilaDato
import cl.duoc.serviciotecnico.ui.components.SelectorDesplegable
import cl.duoc.serviciotecnico.ui.components.TarjetaSeccion
import cl.duoc.serviciotecnico.ui.viewmodel.PerfilViewModel

/** "Mi perfil": la misma pantalla para los 4 roles. Siempre pide la contraseña actual. */
@Composable
fun PerfilScreen(
    onVolver: () -> Unit,
    vm: PerfilViewModel = viewModel(factory = PerfilViewModel.Factory)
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
        topBar = { BarraSuperior("Mi perfil", subtitulo = estado.usuario?.rol?.etiqueta, onVolver = onVolver) },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { relleno ->
        Column(
            modifier = Modifier.fillMaxSize().padding(relleno).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            TarjetaSeccion(titulo = "Tu cuenta", icono = Icons.Outlined.AccountCircle) {
                // La foto se ve en todos los dispositivos porque se guarda en el servidor
                FotoDePerfil(
                    urlFoto = estado.urlFoto,
                    iniciales = estado.iniciales,
                    subiendo = estado.subiendoFoto,
                    onFoto = vm::subirFoto,
                    onQuitar = vm::quitarFoto
                )
                FilaDato(Icons.Outlined.Email, "Correo (usuario de ingreso)", estado.usuario?.correo.orEmpty())
                estado.usuario?.empresaNombre?.let { FilaDato(Icons.Outlined.Business, "Empresa", it) }
                CampoTextoValidado(
                    valor = estado.nombre, onValorCambia = { vm.cambiarCampo(CampoPerfil.NOMBRE, it) },
                    etiqueta = "Nombre completo", icono = Icons.Outlined.Badge, obligatorio = true,
                    capitalizacion = KeyboardCapitalization.Words,
                    error = estado.error(CampoPerfil.NOMBRE), valido = estado.valido(CampoPerfil.NOMBRE), habilitado = habilitado
                )
            }

            TarjetaSeccion(
                titulo = "Cambiar contraseña",
                icono = Icons.Outlined.Lock,
                descripcion = "Opcional: dejala vacia para mantener la actual"
            ) {
                CampoTextoValidado(
                    valor = estado.claveNueva, onValorCambia = { vm.cambiarCampo(CampoPerfil.CLAVE_NUEVA, it) },
                    etiqueta = "Nueva contraseña", icono = Icons.Outlined.Lock,
                    esClave = true, tipoDeTeclado = KeyboardType.Password,
                    error = estado.error(CampoPerfil.CLAVE_NUEVA),
                    valido = estado.valido(CampoPerfil.CLAVE_NUEVA) && estado.claveNueva.isNotEmpty(),
                    habilitado = habilitado
                )
                // Solo se pide repetirla cuando se escribe una nueva
                AnimatedVisibility(visible = estado.claveNueva.isNotEmpty()) {
                    CampoTextoValidado(
                        valor = estado.confirmacion, onValorCambia = { vm.cambiarCampo(CampoPerfil.CONFIRMACION, it) },
                        etiqueta = "Repetir nueva contraseña", icono = Icons.Outlined.Lock, obligatorio = true,
                        esClave = true, tipoDeTeclado = KeyboardType.Password,
                        error = estado.error(CampoPerfil.CONFIRMACION), valido = estado.valido(CampoPerfil.CONFIRMACION),
                        habilitado = habilitado
                    )
                }
            }

            TarjetaSeccion(
                titulo = "Pregunta de seguridad",
                icono = Icons.Outlined.QuestionAnswer,
                // Se muestra la pregunta, nunca la respuesta (se guarda cifrada)
                descripcion = estado.preguntaActual?.let { "Actual: $it" } ?: "Aun no tienes una: definela para poder recuperar tu contraseña"
            ) {
                SelectorDesplegable(
                    etiqueta = "Nueva pregunta",
                    opciones = estado.preguntas,
                    seleccionado = estado.preguntaNueva,
                    textoDe = { it },
                    onSeleccionar = vm::cambiarPregunta,
                    icono = Icons.Outlined.QuestionAnswer,
                    habilitado = habilitado
                )
                AnimatedVisibility(visible = estado.preguntaNueva != null) {
                    CampoTextoValidado(
                        valor = estado.respuesta, onValorCambia = { vm.cambiarCampo(CampoPerfil.RESPUESTA, it) },
                        etiqueta = "Respuesta", icono = Icons.Outlined.Key, obligatorio = true,
                        error = estado.error(CampoPerfil.RESPUESTA), valido = estado.valido(CampoPerfil.RESPUESTA),
                        habilitado = habilitado
                    )
                }
            }

            TarjetaSeccion(
                titulo = "Confirma que eres tu",
                icono = Icons.Outlined.ManageAccounts,
                descripcion = "Para guardar cualquier cambio escribe tu contraseña actual"
            ) {
                CampoTextoValidado(
                    valor = estado.claveActual, onValorCambia = { vm.cambiarCampo(CampoPerfil.CLAVE_ACTUAL, it) },
                    etiqueta = "Contraseña actual", icono = Icons.Outlined.Lock, obligatorio = true,
                    esClave = true, tipoDeTeclado = KeyboardType.Password, accionDelTeclado = ImeAction.Done,
                    error = estado.error(CampoPerfil.CLAVE_ACTUAL), valido = estado.valido(CampoPerfil.CLAVE_ACTUAL),
                    habilitado = habilitado
                )
            }

            BotonGuardar(onClick = vm::guardar, texto = "Guardar cambios", guardando = estado.guardando)
        }
    }
}

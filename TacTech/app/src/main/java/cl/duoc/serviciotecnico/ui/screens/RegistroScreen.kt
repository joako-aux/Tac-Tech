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
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.HowToReg
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.QuestionAnswer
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import cl.duoc.serviciotecnico.domain.model.Rol
import cl.duoc.serviciotecnico.domain.validation.CampoRegistro
import cl.duoc.serviciotecnico.ui.components.BarraSuperior
import cl.duoc.serviciotecnico.ui.components.BotonGuardar
import cl.duoc.serviciotecnico.ui.components.CampoTextoValidado
import cl.duoc.serviciotecnico.ui.components.SelectorDeOpciones
import cl.duoc.serviciotecnico.ui.components.SelectorDesplegable
import cl.duoc.serviciotecnico.ui.components.TarjetaSeccion
import cl.duoc.serviciotecnico.ui.viewmodel.RegistroViewModel

/**
 * Solicitar una cuenta (registro publico). La cuenta queda pendiente: el administrador
 * decide quien entra. Al enviar se vuelve al login con un aviso.
 */
@Composable
fun RegistroScreen(
    onVolver: () -> Unit,
    onEnviada: (String) -> Unit,
    vm: RegistroViewModel = viewModel(factory = RegistroViewModel.Factory)
) {
    val estado by vm.estado.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val habilitado = !estado.enviando

    LaunchedEffect(estado.enviada) { estado.enviada?.let(onEnviada) }
    LaunchedEffect(estado.mensaje) {
        estado.mensaje?.let {
            snackbar.showSnackbar(it)
            vm.mensajeMostrado()
        }
    }

    Scaffold(
        topBar = { BarraSuperior("Solicitar cuenta", subtitulo = "El administrador aprobara tu acceso", onVolver = onVolver) },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { relleno ->
        Column(
            modifier = Modifier.fillMaxSize().padding(relleno).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            TarjetaSeccion(titulo = "Tus datos", icono = Icons.Outlined.Person) {
                CampoTextoValidado(
                    valor = estado.nombre, onValorCambia = { vm.cambiarCampo(CampoRegistro.NOMBRE, it) },
                    etiqueta = "Nombre completo", icono = Icons.Outlined.Person, obligatorio = true,
                    error = estado.error(CampoRegistro.NOMBRE), valido = estado.valido(CampoRegistro.NOMBRE), habilitado = habilitado
                )
                CampoTextoValidado(
                    valor = estado.correo, onValorCambia = { vm.cambiarCampo(CampoRegistro.CORREO, it) },
                    etiqueta = "Correo", icono = Icons.Outlined.Email, obligatorio = true, tipoDeTeclado = KeyboardType.Email,
                    error = estado.error(CampoRegistro.CORREO), valido = estado.valido(CampoRegistro.CORREO), habilitado = habilitado
                )
            }

            TarjetaSeccion(titulo = "Que perfil necesitas", icono = Icons.Outlined.Badge) {
                SelectorDeOpciones(
                    opciones = Rol.entries,
                    seleccionada = estado.rol,
                    etiqueta = { it.etiqueta },
                    onSeleccionar = vm::cambiarRol,
                    habilitado = habilitado,
                    icono = { iconoDeRol(it.name) }
                )
                // Solo los clientes pertenecen a una empresa
                AnimatedVisibility(
                    visible = estado.pideEmpresa,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SelectorDesplegable(
                            etiqueta = "Empresa *",
                            opciones = estado.empresas,
                            seleccionado = estado.empresa,
                            textoDe = { it.nombre },
                            onSeleccionar = vm::cambiarEmpresa,
                            icono = Icons.Outlined.Business,
                            error = estado.error(CampoRegistro.EMPRESA),
                            habilitado = habilitado,
                            textoVacio = "No hay empresas disponibles"
                        )
                        estado.errorEmpresas?.let { error ->
                            Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = vm::cargarEmpresas) { Text("Reintentar") }
                        }
                    }
                }
            }

            TarjetaSeccion(titulo = "Contraseña", icono = Icons.Outlined.Lock) {
                CampoTextoValidado(
                    valor = estado.clave, onValorCambia = { vm.cambiarCampo(CampoRegistro.CLAVE, it) },
                    etiqueta = "Contraseña", icono = Icons.Outlined.Lock, obligatorio = true,
                    esClave = true, tipoDeTeclado = KeyboardType.Password, ayuda = "Minimo 6 caracteres",
                    error = estado.error(CampoRegistro.CLAVE), valido = estado.valido(CampoRegistro.CLAVE), habilitado = habilitado
                )
                CampoTextoValidado(
                    valor = estado.confirmacion, onValorCambia = { vm.cambiarCampo(CampoRegistro.CONFIRMACION, it) },
                    etiqueta = "Repetir contraseña", icono = Icons.Outlined.Lock, obligatorio = true,
                    esClave = true, tipoDeTeclado = KeyboardType.Password,
                    error = estado.error(CampoRegistro.CONFIRMACION), valido = estado.valido(CampoRegistro.CONFIRMACION),
                    habilitado = habilitado
                )
            }

            TarjetaSeccion(
                titulo = "Pregunta de seguridad",
                icono = Icons.Outlined.QuestionAnswer,
                descripcion = "Con ella recuperas tu contraseña si la olvidas"
            ) {
                SelectorDesplegable(
                    etiqueta = "Pregunta *",
                    opciones = estado.preguntas,
                    seleccionado = estado.pregunta.ifBlank { null },
                    textoDe = { it },
                    onSeleccionar = vm::cambiarPregunta,
                    icono = Icons.Outlined.QuestionAnswer,
                    error = estado.error(CampoRegistro.PREGUNTA),
                    habilitado = habilitado
                )
                CampoTextoValidado(
                    valor = estado.respuesta, onValorCambia = { vm.cambiarCampo(CampoRegistro.RESPUESTA, it) },
                    etiqueta = "Respuesta", icono = Icons.Outlined.Key, obligatorio = true,
                    ayuda = "No distingue mayusculas; se guarda cifrada", accionDelTeclado = ImeAction.Done,
                    error = estado.error(CampoRegistro.RESPUESTA), valido = estado.valido(CampoRegistro.RESPUESTA),
                    habilitado = habilitado
                )
            }

            BotonGuardar(onClick = vm::enviar, texto = "Enviar solicitud", icono = Icons.Outlined.HowToReg, guardando = estado.enviando)
        }
    }
}

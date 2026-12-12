package cl.duoc.serviciotecnico.ui.screens

import cl.duoc.serviciotecnico.domain.model.PreguntasSeguridad
import cl.duoc.serviciotecnico.testutil.CLIENTE
import cl.duoc.serviciotecnico.testutil.PruebaDePantalla
import cl.duoc.serviciotecnico.ui.viewmodel.LoginViewModel
import cl.duoc.serviciotecnico.ui.viewmodel.PerfilViewModel
import cl.duoc.serviciotecnico.ui.viewmodel.RecuperarClaveViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Pantallas de la cuenta propia: login (con solicitud de cuenta), recuperar contraseña y Mi perfil. */
@RunWith(RobolectricTestRunner::class)
class CuentaScreensTest : PruebaDePantalla() {

    private val pregunta = PreguntasSeguridad.opciones.first()
    private val acciones = mutableListOf<String>()

    // ---------- Login ----------

    @Test
    fun elLoginOfreceRecuperarYSolicitarCuenta() {
        val vm = LoginViewModel(e.sesion)
        mostrar {
            LoginScreen(
                onIngresado = {},
                onRecuperarClave = { acciones += "recuperar" },
                onSolicitarCuenta = { acciones += "registro" },
                vm = vm
            )
        }
        existeIcono("Logo de TacTech")
        existe("Inspector:", parcial = true)

        tocarBoton("¿Olvidaste tu contraseña?")
        tocarBoton("Solicitar cuenta")

        assertEquals(listOf("recuperar", "registro"), acciones)
    }

    @Test
    fun alVolverDeRecuperarElCorreoQuedaEscrito() {
        val vm = LoginViewModel(e.sesion)
        mostrar { LoginScreen(onIngresado = {}, correoNuevo = "nuevo@clinica.cl", avisoNuevo = "Contraseña actualizada", vm = vm) }

        esperarTexto("Contraseña actualizada")
        assertEquals("nuevo@clinica.cl", vm.estado.value.correo)
    }

    @Test
    fun alVolverDeRecuperarSinAvisoUsaElAvisoPorDefecto() {
        val vm = LoginViewModel(e.sesion)
        mostrar { LoginScreen(onIngresado = {}, correoNuevo = "nuevo@clinica.cl", vm = vm) }

        esperarTexto("Ingresa con tu nueva contraseña")
    }

    // ---------- Recuperar contraseña ----------

    @Test
    fun recuperaLaContrasenaEnDosPasos() {
        e.api.cuentas["nuevo@clinica.cl"] = Triple(pregunta, "Rex", "clave123")
        var recuperada: String? = null
        val vm = RecuperarClaveViewModel(e.cuentaRepository)
        mostrar { RecuperarClaveScreen(onVolver = {}, onRecuperada = { recuperada = it }, vm = vm) }

        escribir("Correo", "nuevo@clinica.cl")
        tocarBoton("Buscar mi pregunta")
        esperarTexto(pregunta)

        escribir("Respuesta", "rex")
        escribir("Nueva contraseña", "nueva123")
        escribir("Repetir nueva contraseña", "nueva123")
        tocarBoton("Cambiar contraseña")

        esperar { recuperada != null }
        assertEquals("nueva123", e.api.cuentas["nuevo@clinica.cl"]!!.third)
    }

    @Test
    fun correoSinCuentaMuestraElAviso() {
        val vm = RecuperarClaveViewModel(e.cuentaRepository)
        mostrar { RecuperarClaveScreen(onVolver = {}, onRecuperada = {}, vm = vm) }

        escribir("Correo", "nadie@clinica.cl")
        tocarBoton("Buscar mi pregunta")

        esperarTexto("No existe una cuenta con ese correo")
        assertFalse(vm.estado.value.enPasoDos)
    }

    // ---------- Mi perfil ----------

    @Test
    fun perfilCambiaNombreClaveYPregunta() {
        sesion(CLIENTE)
        e.api.cuentas[CLIENTE.correo] = Triple(pregunta, "Rex", "clave123")
        var volvio = false
        val vm = PerfilViewModel(e.sesion, e.cuentaRepository)
        mostrar { PerfilScreen(onVolver = { volvio = true }, vm = vm) }
        esperarTexto("Actual: $pregunta")
        existe(CLIENTE.correo)

        escribir("Nombre completo", "Cliente Renombrado")
        escribir("Nueva contraseña", "nueva123")
        escribir("Repetir nueva contraseña", "nueva123")
        tocar("Selecciona una opcion")
        tocar(PreguntasSeguridad.opciones[1])
        escribir("Respuesta", "Santiago")
        escribir("Contraseña actual", "clave123")
        tocarBoton("Guardar cambios")

        esperar { volvio }
        assertEquals("Santiago", e.api.ultimoPerfil?.respuestaSeguridad)
    }

    @Test
    fun perfilSinPreguntaYConClaveIncorrecta() {
        sesion(CLIENTE)
        e.api.cuentas[CLIENTE.correo] = Triple(pregunta, "Rex", "clave123")
        val vm = PerfilViewModel(e.sesion, e.cuentaRepository)
        mostrar { PerfilScreen(onVolver = {}, vm = vm) }

        escribir("Contraseña actual", "equivocada")
        tocarBoton("Guardar cambios")

        esperarTexto("La contraseña actual no es correcta")
        assertTrue(e.api.ultimoPerfil != null)
    }

    @Test
    fun perfilSinPreguntaDefinidaLoIndica() {
        sesion(CLIENTE)
        val vm = PerfilViewModel(e.sesion, e.cuentaRepository)
        mostrar { PerfilScreen(onVolver = {}, vm = vm) }

        esperarTexto("Aun no tienes una", parcial = true)
    }
}

package cl.duoc.serviciotecnico.ui.viewmodel

import cl.duoc.serviciotecnico.domain.model.PreguntasSeguridad
import cl.duoc.serviciotecnico.domain.validation.CampoPerfil
import cl.duoc.serviciotecnico.domain.validation.CampoRecuperar
import cl.duoc.serviciotecnico.testutil.CLIENTE
import cl.duoc.serviciotecnico.testutil.EntornoDePrueba
import cl.duoc.serviciotecnico.testutil.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Capa VIEWMODEL: recuperar la contraseña y Mi perfil (no hay registro publico). */
class CuentaViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val pregunta = PreguntasSeguridad.opciones.first()

    // ---------- Recuperar contraseña ----------

    /** Cuenta creada por el administrador (no hay registro publico). */
    private fun EntornoDePrueba.conCuenta() {
        api.cuentas["nuevo@clinica.cl"] = Triple(pregunta, "Rex", "clave123")
    }

    @Test
    fun recuperarEnDosPasos() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.conCuenta()
        val vm = RecuperarClaveViewModel(e.cuentaRepository)
        assertFalse(vm.estado.value.enPasoDos)

        vm.cambiarCampo(CampoRecuperar.CORREO, "nuevo@clinica.cl")
        vm.buscarPregunta()
        assertEquals(pregunta, vm.estado.value.pregunta)
        assertTrue(vm.estado.value.enPasoDos)
        // Los campos del paso 2 parten sin errores visibles
        assertNull(vm.estado.value.error(CampoRecuperar.RESPUESTA))

        vm.cambiarCampo(CampoRecuperar.RESPUESTA, "rex")
        vm.cambiarCampo(CampoRecuperar.CLAVE, "nueva123")
        vm.cambiarCampo(CampoRecuperar.CONFIRMACION, "nueva123")
        assertTrue(vm.estado.value.valido(CampoRecuperar.CONFIRMACION))
        vm.recuperar()

        assertTrue(vm.estado.value.recuperada)
        assertEquals("nueva123", e.api.cuentas["nuevo@clinica.cl"]!!.third)
    }

    @Test
    fun recuperarConRespuestaIncorrecta() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.conCuenta()
        val vm = RecuperarClaveViewModel(e.cuentaRepository)
        vm.cambiarCampo(CampoRecuperar.CORREO, "nuevo@clinica.cl")
        vm.buscarPregunta()

        vm.cambiarCampo(CampoRecuperar.RESPUESTA, "Firulais")
        vm.cambiarCampo(CampoRecuperar.CLAVE, "nueva123")
        vm.cambiarCampo(CampoRecuperar.CONFIRMACION, "nueva123")
        vm.recuperar()

        assertEquals("La respuesta de seguridad no es correcta", vm.estado.value.mensaje)
        assertFalse(vm.estado.value.recuperada)
        vm.mensajeMostrado()
        assertNull(vm.estado.value.mensaje)
    }

    @Test
    fun recuperarValidaCadaPaso() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.conCuenta()
        val vm = RecuperarClaveViewModel(e.cuentaRepository)

        // Paso 1 con correo invalido
        vm.cambiarCampo(CampoRecuperar.CORREO, "nuevo")
        vm.buscarPregunta()
        assertEquals("Escribe un correo valido", vm.estado.value.mensaje)

        // Correo sin cuenta
        vm.cambiarCampo(CampoRecuperar.CORREO, "nadie@clinica.cl")
        vm.buscarPregunta()
        assertEquals("No existe una cuenta con ese correo", vm.estado.value.mensaje)
        assertFalse(vm.estado.value.enPasoDos)

        // Paso 2 sin completar
        vm.cambiarCampo(CampoRecuperar.CORREO, "nuevo@clinica.cl")
        vm.buscarPregunta()
        vm.recuperar()
        assertEquals("Revisa los campos marcados en rojo", vm.estado.value.mensaje)

        // Cambiar el correo vuelve al paso 1
        vm.cambiarCampo(CampoRecuperar.CORREO, "otro@clinica.cl")
        assertFalse(vm.estado.value.enPasoDos)
    }

    // ---------- Mi perfil ----------

    @Test
    fun perfilCargaElUsuarioYGuardaLosCambios() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.iniciarComo(CLIENTE)
        e.api.cuentas[CLIENTE.correo] = Triple(pregunta, "Rex", "clave123")
        val vm = PerfilViewModel(e.sesion, e.cuentaRepository)
        assertEquals(CLIENTE.nombre, vm.estado.value.nombre)
        assertEquals(pregunta, vm.estado.value.preguntaActual)
        assertEquals(PreguntasSeguridad.opciones.size, vm.estado.value.preguntas.size)

        vm.cambiarCampo(CampoPerfil.NOMBRE, "Cliente Renombrado")
        vm.cambiarCampo(CampoPerfil.CLAVE_ACTUAL, "clave123")
        vm.cambiarCampo(CampoPerfil.CLAVE_NUEVA, "nueva123")
        vm.cambiarCampo(CampoPerfil.CONFIRMACION, "nueva123")
        vm.cambiarPregunta(PreguntasSeguridad.opciones[1])
        vm.cambiarCampo(CampoPerfil.RESPUESTA, " Santiago ")
        vm.guardar()

        assertTrue(vm.estado.value.guardado)
        assertEquals("Cliente Renombrado", e.sesion.usuarioActual()?.nombre)
        val enviado = e.api.ultimoPerfil!!
        assertEquals("nueva123", enviado.claveNueva)
        assertEquals("Santiago", enviado.respuestaSeguridad)
    }

    @Test
    fun perfilSoloNombreNoEnviaClaveNiPregunta() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.iniciarComo(CLIENTE)
        val vm = PerfilViewModel(e.sesion, e.cuentaRepository)
        // Sin pregunta en el servidor: la lista son solo las predefinidas
        assertNull(vm.estado.value.preguntaActual)

        vm.cambiarCampo(CampoPerfil.CLAVE_ACTUAL, "clave123")
        vm.guardar()

        val enviado = e.api.ultimoPerfil!!
        assertNull(enviado.claveNueva)
        assertNull(enviado.preguntaSeguridad)
        assertNull(enviado.respuestaSeguridad)
    }

    @Test
    fun perfilConClaveActualIncorrecta() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.iniciarComo(CLIENTE)
        e.api.cuentas[CLIENTE.correo] = Triple(pregunta, "Rex", "clave123")
        val vm = PerfilViewModel(e.sesion, e.cuentaRepository)

        vm.cambiarCampo(CampoPerfil.CLAVE_ACTUAL, "equivocada")
        vm.guardar()

        assertEquals("La contraseña actual no es correcta", vm.estado.value.mensaje)
        assertFalse(vm.estado.value.guardado)
        vm.mensajeMostrado()
        assertNull(vm.estado.value.mensaje)
    }

    @Test
    fun perfilInvalidoOSinSesionNoSeGuarda() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        val vm = PerfilViewModel(e.sesion, e.cuentaRepository)
        assertNull(vm.estado.value.usuario)

        vm.cambiarCampo(CampoPerfil.NOMBRE, "Carlos Lobos")
        vm.cambiarCampo(CampoPerfil.CLAVE_ACTUAL, "clave123")
        vm.guardar()

        assertEquals("Revisa los campos marcados en rojo", vm.estado.value.mensaje)
        assertNull(e.api.ultimoPerfil)
    }
}

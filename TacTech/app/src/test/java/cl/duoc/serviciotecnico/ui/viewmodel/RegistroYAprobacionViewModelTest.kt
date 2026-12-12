package cl.duoc.serviciotecnico.ui.viewmodel

import cl.duoc.serviciotecnico.domain.model.PreguntasSeguridad
import cl.duoc.serviciotecnico.domain.model.Rol
import cl.duoc.serviciotecnico.domain.validation.CampoCambioClave
import cl.duoc.serviciotecnico.domain.validation.CampoRegistro
import cl.duoc.serviciotecnico.testutil.ADMIN
import cl.duoc.serviciotecnico.testutil.CLIENTE
import cl.duoc.serviciotecnico.testutil.EntornoDePrueba
import cl.duoc.serviciotecnico.testutil.MainDispatcherRule
import cl.duoc.serviciotecnico.testutil.empresaDto
import cl.duoc.serviciotecnico.testutil.usuarioDto
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

/**
 * Capa VIEWMODEL de la gestion de cuentas: registro publico con aprobacion, administrador
 * principal, clave temporal y foto de perfil.
 */
class RegistroYAprobacionViewModelTest {

    @get:Rule
    val main = MainDispatcherRule()

    private val pregunta = PreguntasSeguridad.opciones.first()
    private val principal = ADMIN.copy(principal = true, puedeAprobar = true)

    // ---------- Registro publico ----------

    private fun RegistroViewModel.completar(rol: Rol = Rol.CLIENTE) {
        cambiarCampo(CampoRegistro.NOMBRE, "Ana Perez")
        cambiarCampo(CampoRegistro.CORREO, " Ana@Clinica.cl ")
        cambiarCampo(CampoRegistro.CLAVE, "clave123")
        cambiarCampo(CampoRegistro.CONFIRMACION, "clave123")
        cambiarRol(rol)
        cambiarPregunta(pregunta)
        cambiarCampo(CampoRegistro.RESPUESTA, " Rex ")
    }

    @Test
    fun clienteSolicitaCuentaYQuedaPendiente() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.api.empresas += empresaDto(1)
        val vm = RegistroViewModel(e.cuentaRepository, e.empresaRepository)
        assertEquals(1, vm.estado.value.empresas.size)
        assertTrue(vm.estado.value.pideEmpresa)
        assertEquals(PreguntasSeguridad.opciones, vm.estado.value.preguntas)

        vm.completar()
        vm.cambiarEmpresa(vm.estado.value.empresas.first())
        assertEquals("Clinica Las Condes", vm.estado.value.empresa?.nombre)
        vm.enviar()

        assertEquals("ana@clinica.cl", vm.estado.value.enviada)
        val enviado = e.api.ultimoRegistro!!
        assertEquals("CLIENTE", enviado.rol)
        assertEquals(1L, enviado.empresaId)
        assertEquals("Rex", enviado.respuestaSeguridad)
        assertTrue(e.api.usuarios.single().pendiente)
    }

    @Test
    fun cualquierRolPuedeSolicitarYSinEmpresaSiNoEsCliente() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.api.empresas += empresaDto(1)
        val vm = RegistroViewModel(e.cuentaRepository, e.empresaRepository)
        vm.completar()
        vm.cambiarEmpresa(vm.estado.value.empresas.first())
        // Al cambiar a tecnico se borra la empresa
        vm.cambiarRol(Rol.TECNICO)
        assertNull(vm.estado.value.empresaId)
        assertFalse(vm.estado.value.pideEmpresa)
        vm.enviar()

        assertEquals("TECNICO", e.api.ultimoRegistro!!.rol)
        assertNull(e.api.ultimoRegistro!!.empresaId)
    }

    @Test
    fun registroInvalidoOCorreoRepetido() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        val vm = RegistroViewModel(e.cuentaRepository, e.empresaRepository)

        vm.enviar()
        assertEquals("Revisa los campos marcados en rojo", vm.estado.value.mensaje)
        assertNotNull(vm.estado.value.error(CampoRegistro.NOMBRE))
        vm.mensajeMostrado()
        assertNull(vm.estado.value.mensaje)

        e.api.usuarios += usuarioDto(correo = "ana@clinica.cl")
        vm.completar(Rol.INSPECTOR)
        assertTrue(vm.estado.value.valido(CampoRegistro.RESPUESTA))
        vm.enviar()
        assertEquals("Ya existe una cuenta o una solicitud con el correo ana@clinica.cl", vm.estado.value.mensaje)
        assertNull(vm.estado.value.enviada)
    }

    @Test
    fun sinConexionLasEmpresasSePuedenReintentar() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.api.fallaRed = IOException("sin red")
        val vm = RegistroViewModel(e.cuentaRepository, e.empresaRepository)
        assertNotNull(vm.estado.value.errorEmpresas)

        e.api.fallaRed = null
        e.api.empresas += empresaDto(1)
        vm.cargarEmpresas()
        assertNull(vm.estado.value.errorEmpresas)
        assertEquals(1, vm.estado.value.empresas.size)
    }

    // ---------- Clave temporal ----------

    @Test
    fun cambiaLaClaveTemporalYContinuaASuPanel() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.iniciarComo(CLIENTE.copy(claveTemporal = true))
        e.api.cuentas[CLIENTE.correo] = Triple(pregunta, "Rex", "temp123")
        val vm = CambiarClaveTemporalViewModel(e.sesion, e.cuentaRepository)
        assertEquals("Cliente Demo", vm.estado.value.nombre)

        vm.cambiarCampo(CampoCambioClave.TEMPORAL, "temp123")
        vm.cambiarCampo(CampoCambioClave.NUEVA, "mia12345")
        vm.cambiarCampo(CampoCambioClave.CONFIRMACION, "mia12345")
        assertTrue(vm.estado.value.valido(CampoCambioClave.NUEVA))
        vm.guardar()

        assertEquals(Rol.CLIENTE, vm.estado.value.listoParaRol)
        assertEquals("mia12345", e.api.cuentas[CLIENTE.correo]!!.third)
        // La sesion ya no exige cambiarla
        assertFalse(e.sesion.usuarioActual()!!.claveTemporal)
    }

    @Test
    fun claveTemporalIncorrectaOIgualALaNueva() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.iniciarComo(CLIENTE.copy(claveTemporal = true))
        e.api.cuentas[CLIENTE.correo] = Triple(pregunta, "Rex", "temp123")
        val vm = CambiarClaveTemporalViewModel(e.sesion, e.cuentaRepository)

        vm.cambiarCampo(CampoCambioClave.TEMPORAL, "temp123")
        vm.cambiarCampo(CampoCambioClave.NUEVA, "temp123")
        vm.cambiarCampo(CampoCambioClave.CONFIRMACION, "temp123")
        vm.guardar()
        assertEquals("Revisa los campos marcados en rojo", vm.estado.value.mensaje)
        assertEquals("Debe ser distinta de la contraseña temporal", vm.estado.value.error(CampoCambioClave.NUEVA))

        vm.cambiarCampo(CampoCambioClave.TEMPORAL, "otra999")
        vm.cambiarCampo(CampoCambioClave.NUEVA, "mia12345")
        vm.cambiarCampo(CampoCambioClave.CONFIRMACION, "mia12345")
        vm.guardar()
        assertEquals("La contraseña actual no es correcta", vm.estado.value.mensaje)
        assertNull(vm.estado.value.listoParaRol)
        vm.mensajeMostrado()
        assertNull(vm.estado.value.mensaje)
    }

    @Test
    fun sinSesionNoSeCambiaYCerrarSesionAvisa() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        val vm = CambiarClaveTemporalViewModel(e.sesion, e.cuentaRepository)
        vm.cambiarCampo(CampoCambioClave.TEMPORAL, "temp123")
        vm.cambiarCampo(CampoCambioClave.NUEVA, "mia12345")
        vm.cambiarCampo(CampoCambioClave.CONFIRMACION, "mia12345")
        vm.guardar()
        assertEquals("Tu sesion expiro; vuelve a ingresar", vm.estado.value.mensaje)

        e.iniciarComo(CLIENTE)
        var cerrada = false
        vm.cerrarSesion { cerrada = true }
        assertTrue(cerrada)
        assertNull(e.sesion.usuarioActual())
    }

    // ---------- Solicitudes de cuenta ----------

    @Test
    fun elPrincipalApruebaYRechazaSolicitudes() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.iniciarComo(principal)
        e.api.usuarios += usuarioDto(10, "Ana", "ana@x.cl", Rol.CLIENTE).copy(estadoCuenta = "PENDIENTE")
        e.api.usuarios += usuarioDto(11, "Beto", "beto@x.cl", Rol.TECNICO).copy(estadoCuenta = "PENDIENTE")
        val vm = SolicitudesCuentaViewModel(e.usuarioRepository, e.sesion)
        assertEquals(2, vm.estado.value.solicitudes.size)
        assertFalse(vm.estado.value.cargando)

        vm.aprobar(vm.estado.value.solicitudes.first())
        assertEquals("Ana ya puede ingresar", vm.estado.value.mensaje)
        assertFalse(e.api.usuarios.first { it.id == 10L }.pendiente)

        vm.rechazar(vm.estado.value.solicitudes.single())
        assertEquals("Solicitud de Beto rechazada", vm.estado.value.mensaje)
        assertTrue(vm.estado.value.solicitudes.isEmpty())
        assertTrue(e.api.usuarios.none { it.id == 11L })
        vm.mensajeMostrado()
        assertNull(vm.estado.value.mensaje)
    }

    @Test
    fun sinPermisoNoVeLasSolicitudes() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.iniciarComo(ADMIN)
        val vm = SolicitudesCuentaViewModel(e.usuarioRepository, e.sesion)
        assertEquals("No tienes permiso para aprobar usuarios", vm.estado.value.error)
    }

    @Test
    fun solicitudYaResueltaMuestraElMotivo() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.iniciarComo(principal)
        val ana = usuarioDto(10, "Ana", "ana@x.cl", Rol.CLIENTE).copy(estadoCuenta = "PENDIENTE")
        e.api.usuarios += ana
        val vm = SolicitudesCuentaViewModel(e.usuarioRepository, e.sesion)
        // Otro administrador la aprobo mientras tanto
        e.api.usuarios.replaceAll { it.copy(estadoCuenta = "ACTIVA") }

        vm.aprobar(ana)
        assertEquals("Esa cuenta ya no esta pendiente de aprobacion", vm.estado.value.mensaje)
        assertNull(vm.estado.value.procesando)
        // Sin id no hace nada
        vm.aprobar(ana.copy(id = null))
    }

    // ---------- Formulario de usuario: principal y permiso de aprobar ----------

    @Test
    fun elPrincipalOtorgaElPermisoDeAprobarAOtroAdministrador() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.iniciarComo(principal)
        e.api.usuarios += usuarioDto(2, "Admin Dos", "admin2@tactech.cl", Rol.ADMINISTRADOR)
        val vm = FormularioUsuarioViewModel(2, e.usuarioRepository, e.empresaRepository, e.sesion)
        assertTrue(vm.estado.value.editorEsPrincipal)
        assertTrue(vm.estado.value.muestraPermisoAprobar)

        vm.cambiarPuedeAprobar(true)
        vm.guardar()

        assertTrue(vm.estado.value.guardado)
        assertEquals(true, e.api.ultimoUsuario?.puedeAprobar)
        assertEquals("admin@tactech.cl", e.api.ultimoUsuario?.otorgadoPor)
        assertTrue(e.api.usuarios.first { it.id == 2L }.puedeAprobar)
    }

    @Test
    fun elPrincipalNoSeDesactivaNiCambiaDeRol() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.iniciarComo(principal)
        e.api.usuarios += usuarioDto(1, "Administrador", "admin@tactech.cl", Rol.ADMINISTRADOR).copy(principal = true, puedeAprobar = true)
        val vm = FormularioUsuarioViewModel(1, e.usuarioRepository, e.empresaRepository, e.sesion)
        assertTrue(vm.estado.value.esPrincipal)
        assertFalse(vm.estado.value.muestraPermisoAprobar)

        vm.cambiarRol(Rol.TECNICO)
        vm.cambiarActivo(false)

        assertEquals(Rol.ADMINISTRADOR, vm.estado.value.rol)
        assertTrue(vm.estado.value.activo)
    }

    @Test
    fun unAdministradorComunNoVeElPermiso() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.iniciarComo(ADMIN)
        e.api.usuarios += usuarioDto(2, "Admin Dos", "admin2@tactech.cl", Rol.ADMINISTRADOR)
        val vm = FormularioUsuarioViewModel(2, e.usuarioRepository, e.empresaRepository, e.sesion)
        assertFalse(vm.estado.value.muestraPermisoAprobar)
        vm.guardar()
        assertTrue(vm.estado.value.guardado)
        // No se manda el permiso: queda como esta en el servidor
        assertNull(e.api.ultimoUsuario?.puedeAprobar)
    }

    // ---------- Foto de perfil ----------

    @Test
    fun subeYQuitaLaFotoDePerfil() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.iniciarComo(CLIENTE)
        val vm = PerfilViewModel(e.sesion, e.cuentaRepository)
        assertNull(vm.estado.value.urlFoto)
        assertEquals("CD", vm.estado.value.iniciales)

        vm.subirFoto(byteArrayOf(1, 2, 3))
        assertEquals("Foto de perfil actualizada", vm.estado.value.mensaje)
        assertTrue(vm.estado.value.urlFoto!!.contains("api/usuarios/foto?correo=cliente%40tactech.cl"))
        assertEquals("AQID", e.api.ultimaFoto!!.fotoBase64)
        assertNotNull(e.sesion.usuarioActual()!!.fotoActualizada)

        vm.quitarFoto()
        assertNull(vm.estado.value.urlFoto)
        assertNull(e.sesion.usuarioActual()!!.fotoActualizada)
    }

    @Test
    fun fotoIlegibleOSinConexion() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.iniciarComo(CLIENTE)
        val vm = PerfilViewModel(e.sesion, e.cuentaRepository)

        vm.subirFoto(null)
        assertEquals("No se pudo leer la imagen", vm.estado.value.mensaje)

        e.api.fallaRed = IOException("sin red")
        vm.subirFoto(byteArrayOf(1))
        assertFalse(vm.estado.value.subiendoFoto)
        assertNotNull(vm.estado.value.mensaje)
    }

    @Test
    fun laUrlDeLaFotoCambiaConCadaVersion() {
        val a = urlFotoPerfil("a@x.cl", "1")
        val b = urlFotoPerfil("a@x.cl", "2")
        assertTrue(a != b)
        assertTrue(urlFotoPerfil("a@x.cl", null).endsWith("&v="))
    }
}

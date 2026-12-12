package cl.duoc.serviciotecnico.ui.screens

import cl.duoc.serviciotecnico.domain.model.PreguntasSeguridad
import cl.duoc.serviciotecnico.domain.model.Rol
import cl.duoc.serviciotecnico.testutil.ADMIN
import cl.duoc.serviciotecnico.testutil.CLIENTE
import cl.duoc.serviciotecnico.testutil.PruebaDePantalla
import cl.duoc.serviciotecnico.testutil.usuarioDto
import cl.duoc.serviciotecnico.ui.viewmodel.AdminViewModel
import cl.duoc.serviciotecnico.ui.viewmodel.CambiarClaveTemporalViewModel
import cl.duoc.serviciotecnico.ui.viewmodel.FormularioUsuarioViewModel
import cl.duoc.serviciotecnico.ui.viewmodel.PerfilViewModel
import cl.duoc.serviciotecnico.ui.viewmodel.RegistroViewModel
import cl.duoc.serviciotecnico.ui.viewmodel.SolicitudesCuentaViewModel
import cl.duoc.serviciotecnico.ui.viewmodel.UsuariosViewModel
import android.Manifest
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/** Pantallas de la gestion de cuentas: solicitar cuenta, clave temporal, aprobaciones y foto. */
@RunWith(RobolectricTestRunner::class)
class RegistroYAprobacionScreensTest : PruebaDePantalla() {

    private val pregunta = PreguntasSeguridad.opciones.first()
    private val principal = ADMIN.copy(principal = true, puedeAprobar = true)

    @Test
    fun solicitarCuentaComoTecnico() {
        var enviada: String? = null
        val vm = RegistroViewModel(e.cuentaRepository, e.empresaRepository)
        mostrar { RegistroScreen(onVolver = {}, onEnviada = { enviada = it }, vm = vm) }
        existe("El administrador aprobara tu acceso")

        escribir("Nombre completo", "Beto Soto")
        escribir("Correo", "beto@tactech.cl")
        tocar("Tecnico")
        escribir("Contraseña", "clave123")
        escribir("Repetir contraseña", "clave123")
        tocar("Selecciona una opcion")
        tocar(pregunta)
        escribir("Respuesta", "Rex")
        tocarBoton("Enviar solicitud")

        esperar { enviada != null }
        assertEquals("beto@tactech.cl", enviada)
        assertEquals("TECNICO", e.api.ultimoRegistro!!.rol)
    }

    @Test
    fun solicitarCuentaIncompletaMarcaLosErrores() {
        val vm = RegistroViewModel(e.cuentaRepository, e.empresaRepository)
        mostrar { RegistroScreen(onVolver = {}, onEnviada = {}, vm = vm) }

        tocarBoton("Enviar solicitud")

        esperarTexto("Revisa los campos marcados en rojo")
        existe("Elige la empresa a la que perteneces")
    }

    @Test
    fun cambiarLaClaveTemporal() {
        sesion(CLIENTE.copy(claveTemporal = true))
        e.api.cuentas[CLIENTE.correo] = Triple(pregunta, "Rex", "temp123")
        var rol: Rol? = null
        val vm = CambiarClaveTemporalViewModel(e.sesion, e.cuentaRepository)
        mostrar { CambiarClaveTemporalScreen(onListo = { rol = it }, onSesionCerrada = {}, vm = vm) }
        esperarTexto("Cliente Demo")
        existe("Tu contraseña es temporal")

        escribir("Contraseña temporal", "temp123")
        escribir("Nueva contraseña", "mia12345")
        escribir("Repetir nueva contraseña", "mia12345")
        tocarBoton("Guardar y continuar")

        esperar { rol != null }
        assertEquals(Rol.CLIENTE, rol)
    }

    @Test
    fun laClaveTemporalPermiteCerrarSesion() {
        sesion(CLIENTE.copy(claveTemporal = true))
        var cerrada = false
        val vm = CambiarClaveTemporalViewModel(e.sesion, e.cuentaRepository)
        mostrar { CambiarClaveTemporalScreen(onListo = {}, onSesionCerrada = { cerrada = true }, vm = vm) }

        tocarBoton("Guardar y continuar")
        esperarTexto("Revisa los campos marcados en rojo")
        tocarIcono("Cerrar sesion")

        esperar { cerrada }
    }

    @Test
    fun apruebaYRechazaSolicitudesDeCuenta() {
        sesion(principal)
        e.api.usuarios += usuarioDto(10, "Ana Perez", "ana@x.cl", Rol.CLIENTE).copy(estadoCuenta = "PENDIENTE")
        e.api.usuarios += usuarioDto(11, "Beto Soto", "beto@x.cl", Rol.TECNICO).copy(estadoCuenta = "PENDIENTE")
        val vm = SolicitudesCuentaViewModel(e.usuarioRepository, e.sesion)
        mostrar { SolicitudesCuentaScreen(onVolver = {}, vm = vm) }
        esperarTexto("Ana Perez")
        existe("Pide: Tecnico", parcial = true)

        tocarBoton("Aprobar")
        esperarTexto("Ana Perez ya puede ingresar")

        tocarBoton("Rechazar")
        assertTrue(hayDialogo())
        tocarEnDialogo("Rechazar")
        esperarTexto("Sin solicitudes")
        assertTrue(e.api.usuarios.none { it.id == 11L })
    }

    @Test
    fun cancelarElRechazoNoBorraNada() {
        sesion(principal)
        e.api.usuarios += usuarioDto(11, "Beto Soto", "beto@x.cl", Rol.TECNICO).copy(estadoCuenta = "PENDIENTE")
        val vm = SolicitudesCuentaViewModel(e.usuarioRepository, e.sesion)
        mostrar { SolicitudesCuentaScreen(onVolver = {}, vm = vm) }
        esperarTexto("Beto Soto")

        tocarBoton("Rechazar")
        tocarEnDialogo("Cancelar")
        assertFalse(hayDialogo())
        assertEquals(1, e.api.usuarios.size)
    }

    @Test
    fun sinPermisoLasSolicitudesMuestranElError() {
        sesion(ADMIN)
        val vm = SolicitudesCuentaViewModel(e.usuarioRepository, e.sesion)
        mostrar { SolicitudesCuentaScreen(onVolver = {}, vm = vm) }
        esperarTexto("No tienes permiso para aprobar usuarios")
        tocarBoton("Reintentar")
        esperarTexto("No se pudo cargar")
    }

    @Test
    fun elPanelMuestraSolicitudesDeCuentaSoloConPermiso() {
        sesion(principal)
        var abiertas = false
        val vm = AdminViewModel(e.ticketRepository, e.solicitudRepository, e.sesion, e.sincronizacion)
        mostrar {
            AdminHomeScreen(
                onGestionarTickets = { _, _ -> }, onSolicitudes = {}, onUsuarios = {}, onEmpresas = {},
                onSesionCerrada = {}, onSolicitudesCuenta = { abiertas = true }, vm = vm
            )
        }
        esperarTexto("Solicitudes de cuenta")
        tocar("Solicitudes de cuenta")
        assertTrue(abiertas)
    }

    @Test
    fun unAdministradorSinPermisoNoVeLasSolicitudesDeCuenta() {
        sesion(ADMIN)
        val vm = AdminViewModel(e.ticketRepository, e.solicitudRepository, e.sesion, e.sincronizacion)
        mostrar {
            AdminHomeScreen(onGestionarTickets = { _, _ -> }, onSolicitudes = {}, onUsuarios = {}, onEmpresas = {}, onSesionCerrada = {}, vm = vm)
        }
        esperarTexto("Panel administrador")
        noExiste("Solicitudes de cuenta")
    }

    @Test
    fun elPrincipalSeMarcaYNoSePuedeEliminar() {
        e.api.usuarios += usuarioDto(1, "Administrador", "admin@tactech.cl", Rol.ADMINISTRADOR).copy(principal = true, puedeAprobar = true)
        e.api.usuarios += usuarioDto(2, "Admin Dos", "admin2@tactech.cl", Rol.ADMINISTRADOR).copy(puedeAprobar = true)
        val vm = UsuariosViewModel(e.usuarioRepository)
        mostrar { UsuariosAdminScreen(onVolver = {}, onNuevoUsuario = {}, onEditarUsuario = {}, vm = vm) }
        esperarTexto("Admin Dos")
        existe("Principal", parcial = true)
        existe("Aprueba cuentas", parcial = true)
        existeIcono("Eliminar Admin Dos")
        check(compose.onAllNodes(androidx.compose.ui.test.hasContentDescription("Eliminar Administrador")).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun elAdministradorVeLaFotoDeCadaUsuario() {
        e.api.usuarios += usuarioDto(3, "Tecnico Con Foto", "tec@tactech.cl", Rol.TECNICO).copy(fotoActualizada = "2026-12-11T10:00")
        e.api.usuarios += usuarioDto(4, "Tecnico Sin Foto", "tec2@tactech.cl", Rol.TECNICO)
        val vm = UsuariosViewModel(e.usuarioRepository)
        mostrar { UsuariosAdminScreen(onVolver = {}, onNuevoUsuario = {}, onEditarUsuario = {}, vm = vm) }
        esperarTexto("Tecnico Sin Foto")
        existeIcono("Foto de Tecnico Con Foto")
        check(compose.onAllNodes(androidx.compose.ui.test.hasContentDescription("Foto de Tecnico Sin Foto")).fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun elPrincipalOtorgaElPermisoDesdeElFormulario() {
        sesion(principal)
        e.api.usuarios += usuarioDto(2, "Admin Dos", "admin2@tactech.cl", Rol.ADMINISTRADOR)
        var volvio = false
        val vm = FormularioUsuarioViewModel(2, e.usuarioRepository, e.empresaRepository, e.sesion)
        mostrar { FormularioUsuarioScreen(usuarioId = 2, onVolver = { volvio = true }, vm = vm) }
        esperarTexto("Puede aprobar usuarios")
        existe("Temporal", parcial = true)

        // El primer interruptor del formulario es "Puede aprobar usuarios"
        compose.onAllNodes(isToggleable()).onFirst().performClick()
        compose.waitForIdle()
        tocarBoton("Guardar cambios")

        esperar { volvio }
        assertEquals(true, e.api.ultimoUsuario?.puedeAprobar)
    }

    @Test
    fun elFormularioDelPrincipalAvisaQueEstaProtegido() {
        sesion(principal)
        e.api.usuarios += usuarioDto(1, "Administrador", "admin@tactech.cl", Rol.ADMINISTRADOR).copy(principal = true, puedeAprobar = true)
        val vm = FormularioUsuarioViewModel(1, e.usuarioRepository, e.empresaRepository, e.sesion)
        mostrar { FormularioUsuarioScreen(usuarioId = 1, onVolver = {}, vm = vm) }
        esperarTexto("Administrador principal", parcial = true)
        noExiste("Puede aprobar usuarios")
    }

    @Test
    fun elPerfilMuestraLaFotoYSusBotones() {
        sesion(CLIENTE.copy(fotoActualizada = "2026-12-11T10:00"))
        val vm = PerfilViewModel(e.sesion, e.cuentaRepository)
        mostrar { PerfilScreen(onVolver = {}, vm = vm) }
        existeIcono("Foto de perfil")
        existe("Camara", parcial = true)
        existe("Galeria", parcial = true)
        existe("Quitar", parcial = true)
        // Abren el selector del sistema (sin resultado en la prueba): no deben fallar
        tocar("Galeria", parcial = true)
        tocar("Camara", parcial = true)
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.CAMERA)
        tocar("Camara", parcial = true)

        tocar("Quitar", parcial = true)
        esperarTexto("Foto de perfil actualizada")
        noExiste("Quitar", parcial = true)
    }

    @Test
    fun sinFotoSeVenLasIniciales() {
        sesion(CLIENTE)
        val vm = PerfilViewModel(e.sesion, e.cuentaRepository)
        mostrar { PerfilScreen(onVolver = {}, vm = vm) }
        esperarTexto("CD")
        noExiste("Quitar", parcial = true)
    }
}

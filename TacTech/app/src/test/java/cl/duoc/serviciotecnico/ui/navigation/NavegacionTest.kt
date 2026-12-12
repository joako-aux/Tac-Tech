package cl.duoc.serviciotecnico.ui.navigation

import cl.duoc.serviciotecnico.domain.model.Usuario
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import cl.duoc.serviciotecnico.ServicioTecnicoApp
import cl.duoc.serviciotecnico.domain.model.Rol
import cl.duoc.serviciotecnico.ui.theme.ServicioTecnicoTheme
import cl.duoc.serviciotecnico.ui.viewmodel.FiltroAdmin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Navegacion: cada rol parte en su panel y cada ruta del grafo abre su pantalla con los
 * argumentos correctos. Usa la app real (ServicioTecnicoApp) igual que MainActivity.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = ServicioTecnicoApp::class)
class NavegacionTest {

    @get:Rule
    val compose = createComposeRule()

    private lateinit var nav: NavHostController

    private fun abrir(inicio: String = Rutas.LOGIN) {
        compose.setContent {
            ServicioTecnicoTheme(enOscuro = false) {
                val controlador = rememberNavController()
                nav = controlador
                GrafoNavegacion(controlador, inicio)
            }
        }
        compose.waitForIdle()
    }

    private fun ir(ruta: String) {
        compose.runOnUiThread { nav.navigate(ruta) }
        compose.waitForIdle()
    }

    private fun rutaActual(): String? = nav.currentDestination?.route

    private fun esperarTexto(texto: String) {
        compose.waitUntil(10_000) { compose.onAllNodesWithText(texto, substring = true).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun cadaRolParteEnSuPanel() {
        assertEquals(Rutas.ADMIN_HOME, rutaDeInicio(Rol.ADMINISTRADOR))
        assertEquals(Rutas.LISTADO_TICKETS, rutaDeInicio(Rol.TECNICO))
        assertEquals(Rutas.CLIENTE_HOME, rutaDeInicio(Rol.CLIENTE))
        assertEquals(Rutas.INSPECTOR_HOME, rutaDeInicio(Rol.INSPECTOR))
    }

    @Test
    fun lasRutasConArgumentosSeArmanBien() {
        assertEquals("inspector/inspeccion?ticketId=t-1&encargoId=", Rutas.formularioInspeccion("t-1", null))
        assertEquals("inspector/inspeccion?ticketId=&encargoId=i-1", Rutas.formularioInspeccion(null, "i-1"))
        assertEquals("inspecciones/i-1", Rutas.detalleInspeccion("i-1"))
        assertEquals("admin/usuarios/-1", Rutas.adminUsuarioForm(null))
        assertEquals("admin/empresas/7", Rutas.adminEmpresaForm(7))
    }

    @Test
    fun laSesionDecideLaPantallaDeInicio() {
        assertEquals(Rutas.LOGIN, rutaSegunSesion(null))
        assertEquals(Rutas.CLIENTE_HOME, rutaSegunSesion(Usuario("c@x.cl", "C", Rol.CLIENTE)))
        // Clave temporal puesta por el administrador: primero se cambia
        assertEquals(Rutas.CAMBIAR_CLAVE, rutaSegunSesion(Usuario("c@x.cl", "C", Rol.CLIENTE, claveTemporal = true)))
    }

    @Test
    fun desdeElLoginSeSolicitaUnaCuentaYSeVuelveConElAviso() {
        abrir()
        esperarTexto("Iniciar sesion")
        compose.onAllNodesWithText("Solicitar cuenta").onFirst().performClick()
        compose.waitForIdle()
        assertEquals(Rutas.REGISTRO, rutaActual())

        compose.runOnUiThread { volverAlLogin(nav, "nuevo@clinica.cl", "Solicitud enviada") }
        compose.waitForIdle()
        assertEquals(Rutas.LOGIN, rutaActual())
        esperarTexto("Solicitud enviada")
    }

    @Test
    fun rutasDeClaveTemporalYSolicitudesDeCuenta() {
        abrir()
        ir(Rutas.CAMBIAR_CLAVE)
        assertEquals(Rutas.CAMBIAR_CLAVE, rutaActual())
        esperarTexto("Tu contraseña es temporal")
        ir(Rutas.ADMIN_SOLICITUDES_CUENTA)
        assertEquals(Rutas.ADMIN_SOLICITUDES_CUENTA, rutaActual())
    }

    @Test
    fun desdeElLoginSeVaALaRecuperacion() {
        abrir()
        esperarTexto("Iniciar sesion")

        compose.onAllNodesWithText("¿Olvidaste tu contraseña?").onFirst().performClick()
        compose.waitForIdle()
        assertEquals(Rutas.RECUPERAR_CLAVE, rutaActual())
        compose.onAllNodesWithContentDescription("Volver").onFirst().performClick()
        compose.waitForIdle()
        assertEquals(Rutas.LOGIN, rutaActual())
    }

    @Test
    fun alVolverDeRecuperarElLoginMuestraElAviso() {
        abrir()
        ir(Rutas.RECUPERAR_CLAVE)

        compose.runOnUiThread { volverAlLogin(nav, "nuevo@clinica.cl", "Contraseña actualizada. Ingresa con la nueva") }
        compose.waitForIdle()

        assertEquals(Rutas.LOGIN, rutaActual())
        esperarTexto("Contraseña actualizada")
        esperarTexto("nuevo@clinica.cl")
    }

    @Test
    fun rutasDeCuentaClienteYTecnico() {
        abrir()
        ir(Rutas.PERFIL)
        assertEquals(Rutas.PERFIL, rutaActual())
        ir(Rutas.CLIENTE_HOME)
        assertEquals(Rutas.CLIENTE_HOME, rutaActual())
        ir(Rutas.NUEVA_SOLICITUD)
        assertEquals(Rutas.NUEVA_SOLICITUD, rutaActual())
        ir(Rutas.LISTADO_TICKETS)
        assertEquals(Rutas.LISTADO_TICKETS, rutaActual())
        ir(Rutas.detalleTicket("t-1"))
        assertEquals(Rutas.DETALLE_TICKET, rutaActual())
        ir(Rutas.formularioGuia("t-1"))
        assertEquals(Rutas.FORMULARIO_GUIA, rutaActual())
        ir(Rutas.detalleGuia("g-1"))
        assertEquals(Rutas.DETALLE_GUIA, rutaActual())
    }

    @Test
    fun rutasDelInspector() {
        abrir(Rutas.INSPECTOR_HOME)
        assertEquals(Rutas.INSPECTOR_HOME, rutaActual())
        ir(Rutas.formularioInspeccion("t-1", null))
        assertEquals(Rutas.FORMULARIO_INSPECCION, rutaActual())
        assertEquals("t-1", nav.currentBackStackEntry?.arguments?.getString(Rutas.ARG_TICKET_ID))
        ir(Rutas.formularioInspeccion(null, "i-1"))
        assertEquals("i-1", nav.currentBackStackEntry?.arguments?.getString(Rutas.ARG_ENCARGO_ID))
        ir(Rutas.detalleInspeccion("i-1"))
        assertEquals(Rutas.DETALLE_INSPECCION, rutaActual())
        compose.onAllNodesWithContentDescription("Volver").onFirst().performClick()
        compose.waitForIdle()
        assertEquals(Rutas.FORMULARIO_INSPECCION, rutaActual())
    }

    @Test
    fun rutasDelAdministrador() {
        abrir(Rutas.ADMIN_HOME)
        assertEquals(Rutas.ADMIN_HOME, rutaActual())
        ir(Rutas.ADMIN_INSPECCIONES)
        assertEquals(Rutas.ADMIN_INSPECCIONES, rutaActual())
        ir(Rutas.ADMIN_ASIGNAR_INSPECCION)
        assertEquals(Rutas.ADMIN_ASIGNAR_INSPECCION, rutaActual())
        ir(Rutas.ADMIN_SOLICITUDES)
        assertEquals(Rutas.ADMIN_SOLICITUDES, rutaActual())
        ir(Rutas.adminSolicitud("s-1"))
        assertEquals(Rutas.ADMIN_SOLICITUD, rutaActual())
        ir(Rutas.ADMIN_USUARIOS)
        assertEquals(Rutas.ADMIN_USUARIOS, rutaActual())
        ir(Rutas.adminUsuarioForm(null))
        assertEquals(Rutas.ADMIN_USUARIO_FORM, rutaActual())
        ir(Rutas.ADMIN_EMPRESAS)
        assertEquals(Rutas.ADMIN_EMPRESAS, rutaActual())
        ir(Rutas.adminEmpresaForm(3))
        assertEquals(Rutas.ADMIN_EMPRESA_FORM, rutaActual())
        ir(Rutas.adminTickets(FiltroAdmin.TODOS.name, "tecnico@tactech.cl"))
        assertEquals(Rutas.ADMIN_TICKETS, rutaActual())
        ir(Rutas.adminTickets("NO_EXISTE", null))
        assertEquals(Rutas.ADMIN_TICKETS, rutaActual())
    }
}

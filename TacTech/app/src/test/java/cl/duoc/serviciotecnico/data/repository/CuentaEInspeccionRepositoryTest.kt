package cl.duoc.serviciotecnico.data.repository

import cl.duoc.serviciotecnico.data.remote.Resultado
import cl.duoc.serviciotecnico.data.remote.dto.PerfilRequest
import cl.duoc.serviciotecnico.domain.model.EstadoInspeccion
import cl.duoc.serviciotecnico.domain.model.ResultadoInspeccion
import cl.duoc.serviciotecnico.testutil.CLIENTE
import cl.duoc.serviciotecnico.testutil.EntornoDePrueba
import cl.duoc.serviciotecnico.testutil.INSPECTOR
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** Capa REPOSITORY: la cuenta propia (recuperacion y perfil) y las inspecciones. */
class CuentaEInspeccionRepositoryTest {

    /** Cuenta creada por el administrador con su pregunta de seguridad. */
    private fun EntornoDePrueba.conCuenta() {
        api.cuentas["nuevo@clinica.cl"] = Triple("¿En que ciudad naciste?", "Santiago", "clave123")
    }

    @Test
    fun preguntaYRecuperacionDeLaContrasena() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.conCuenta()

        // El correo se normaliza antes de preguntar
        val pregunta = e.cuentaRepository.preguntaDe("  NUEVO@clinica.cl ")
        assertEquals("¿En que ciudad naciste?", (pregunta as Resultado.Exito).dato)

        val mala = e.cuentaRepository.recuperarClave("nuevo@clinica.cl", "Valparaiso", "nueva123")
        assertEquals("La respuesta de seguridad no es correcta", (mala as Resultado.Error).mensaje)

        val buena = e.cuentaRepository.recuperarClave("nuevo@clinica.cl", "santiago", "nueva123")
        assertTrue(buena is Resultado.Exito)
        assertEquals("nueva123", e.api.cuentas["nuevo@clinica.cl"]!!.third)
    }

    @Test
    fun correoSinCuentaNoTienePregunta() = runTest {
        val e = EntornoDePrueba(backgroundScope)

        val r = e.cuentaRepository.preguntaDe("nadie@clinica.cl")

        assertEquals("No existe una cuenta con ese correo", (r as Resultado.Error).mensaje)
        assertNull(e.cuentaRepository.preguntaActual("nadie@clinica.cl"))
        val recuperar = e.cuentaRepository.recuperarClave("nadie@clinica.cl", "x", "nueva123")
        assertTrue(recuperar is Resultado.Error)
    }

    @Test
    fun actualizarPerfilCambiaElNombreDeLaSesion() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.iniciarComo(CLIENTE)

        val r = e.cuentaRepository.actualizarPerfil(
            PerfilRequest(CLIENTE.correo, "clave123", "Cliente Renombrado", null, null, null)
        )

        assertTrue(r is Resultado.Exito)
        assertEquals("Cliente Renombrado", e.sesion.usuarioActual()?.nombre)
    }

    @Test
    fun perfilSinConexionNoTocaLaSesion() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        e.iniciarComo(CLIENTE)
        e.api.fallaRed = IOException("sin red")

        val r = e.cuentaRepository.actualizarPerfil(
            PerfilRequest(CLIENTE.correo, "clave123", "Otro Nombre", null, null, null)
        )

        assertTrue(r is Resultado.Error)
        assertEquals(CLIENTE.nombre, e.sesion.usuarioActual()?.nombre)
    }

    // ---------- Inspecciones ----------

    @Test
    fun elAdministradorEncargaYElInspectorLaRealiza() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        val repo = e.inspeccionRepository

        val encargo = repo.asignar("t-1", INSPECTOR.correo, INSPECTOR.nombre, "admin@tactech.cl", "  Reclamo del cliente  ")
        assertEquals(EstadoInspeccion.ASIGNADA, encargo.estado)
        assertEquals("Reclamo del cliente", encargo.motivo)
        assertTrue(encargo.pendienteSync)

        val visita = ResultadoDeVisita(ResultadoInspeccion.NO_CONFORME, " Falta limpieza ", "content://f", -33.4, -70.6, 42.0)
        val realizada = repo.registrar(encargo.id, "t-1", "g-1", INSPECTOR.correo, INSPECTOR.nombre, visita)

        assertEquals(encargo.id, realizada.id)
        assertEquals("admin@tactech.cl", realizada.asignadaPor)
        assertEquals(EstadoInspeccion.REALIZADA, realizada.estado)
        assertEquals("Falta limpieza", realizada.comentario)
        assertEquals(42.0, realizada.distanciaMetros!!, 0.0)
        assertNotNull(realizada.fechaInspeccion)
        assertEquals(1, e.inspecciones.todas.size)
        assertEquals(realizada, repo.obtener(encargo.id))
    }

    @Test
    fun elInspectorFiscalizaLibrementeSinEncargo() = runTest {
        val e = EntornoDePrueba(backgroundScope)
        val repo = e.inspeccionRepository
        val visita = ResultadoDeVisita(ResultadoInspeccion.CONFORME, "Todo en orden", "content://f", -33.4, -70.6, null)

        val nueva = repo.registrar(null, "t-2", null, INSPECTOR.correo, INSPECTOR.nombre, visita)
        // Un id de encargo que no existe tambien crea una nueva
        repo.registrar("no-existe", "t-3", null, INSPECTOR.correo, INSPECTOR.nombre, visita)

        assertNull(nueva.asignadaPor)
        assertNull(nueva.distanciaMetros)
        assertEquals(2, repo.observarTodas().first().size)
        assertEquals(2, repo.observarDeInspector(INSPECTOR.correo).first().size)
        assertEquals(listOf(nueva.id), repo.observarPorTicket("t-2").first().map { it.id })
        assertEquals(nueva.id, repo.observar(nueva.id).first()?.id)
    }
}

package cl.duoc.serviciotecnico.domain.validation

import cl.duoc.serviciotecnico.domain.model.ResultadoInspeccion
import cl.duoc.serviciotecnico.domain.model.Rol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Capa DOMAIN: reglas de los formularios nuevos (usuario con pregunta, recuperar, perfil, inspeccion, encargo). */
class ValidadoresCuentaEInspeccionTest {

    // ---------- Confirmacion de contraseña ----------

    @Test
    fun confirmacionDeContrasena() {
        assertEquals("Repite la contraseña", Validaciones.confirmacion("clave123", ""))
        assertEquals("Las contraseñas no coinciden", Validaciones.confirmacion("clave123", "clave124"))
        assertNull(Validaciones.confirmacion("clave123", "clave123"))
    }

    // ---------- Usuario creado por el administrador: pregunta obligatoria ----------

    @Test
    fun usuarioNuevoDeCualquierRolExigePreguntaYRespuesta() {
        Rol.entries.forEach { rol ->
            val errores = ValidadorUsuario.validar("Ana Rojas", "ana@tactech.cl", "clave123", rol, 1, esNuevo = true)
            assertEquals("Elige una pregunta de seguridad", errores[CampoUsuario.PREGUNTA])
            assertTrue(CampoUsuario.RESPUESTA in errores)
        }
    }

    @Test
    fun inspectorNuevoConPreguntaYRespuestaEsValido() {
        val errores = ValidadorUsuario.validar(
            "Ana Rojas", "ana@tactech.cl", "clave123", Rol.INSPECTOR, null, esNuevo = true,
            pregunta = "¿En que ciudad naciste?", respuesta = "Santiago"
        )
        assertTrue(errores.isEmpty())
    }

    @Test
    fun alEditarLaPreguntaEsOpcionalPeroConRespuesta() {
        assertTrue(ValidadorUsuario.validar("Ana Rojas", "ana@tactech.cl", "", Rol.TECNICO, null, esNuevo = false).isEmpty())
        val errores = ValidadorUsuario.validar(
            "Ana Rojas", "ana@tactech.cl", "", Rol.TECNICO, null, esNuevo = false, pregunta = "¿En que ciudad naciste?"
        )
        assertEquals(setOf(CampoUsuario.RESPUESTA), errores.keys)
    }

    // ---------- Recuperar contraseña ----------

    @Test
    fun recuperarPasoUnoSoloRevisaElCorreo() {
        assertTrue(ValidadorRecuperar.validarCorreo("carlos@clinica.cl").isEmpty())
        assertEquals(setOf(CampoRecuperar.CORREO), ValidadorRecuperar.validarCorreo("carlos").keys)
    }

    @Test
    fun recuperarPasoDos() {
        assertTrue(ValidadorRecuperar.validar("carlos@clinica.cl", "Santiago", "nueva123", "nueva123").isEmpty())
        val errores = ValidadorRecuperar.validar("carlos@clinica.cl", "", "123", "456")
        assertEquals(setOf(CampoRecuperar.RESPUESTA, CampoRecuperar.CLAVE, CampoRecuperar.CONFIRMACION), errores.keys)
    }

    // ---------- Mi perfil ----------

    @Test
    fun perfilSoloConNombreYClaveActual() {
        assertTrue(ValidadorPerfil.validar(DatosPerfil("Carlos Lobos", "clave123", "", "", false, "")).isEmpty())
    }

    @Test
    fun perfilSinClaveActualNoSeGuarda() {
        val errores = ValidadorPerfil.validar(DatosPerfil("Carlos Lobos", "", "", "", false, ""))
        assertEquals(setOf(CampoPerfil.CLAVE_ACTUAL), errores.keys)
    }

    @Test
    fun perfilConClaveNuevaYPreguntaNueva() {
        val errores = ValidadorPerfil.validar(DatosPerfil("C", "clave123", "123", "", true, ""))
        assertEquals(
            setOf(CampoPerfil.NOMBRE, CampoPerfil.CLAVE_NUEVA, CampoPerfil.CONFIRMACION, CampoPerfil.RESPUESTA),
            errores.keys
        )
        assertTrue(ValidadorPerfil.validar(DatosPerfil("Carlos Lobos", "clave123", "nueva123", "nueva123", true, "Rex")).isEmpty())
    }

    // ---------- Inspeccion en terreno ----------

    @Test
    fun inspeccionSinEvidenciaNoSeGuarda() {
        val errores = ValidadorInspeccion.validar(DatosInspeccion(null, "corto", tieneFoto = false, tieneUbicacion = false))
        assertEquals(CampoInspeccion.entries.toSet(), errores.keys)
        assertEquals("Indica si el trabajo esta conforme o no", errores[CampoInspeccion.RESULTADO])
        assertEquals("Debes tomar una fotografia de la visita", errores[CampoInspeccion.FOTO])
        assertEquals("Toma la foto: tu ubicacion se registra con ella", errores[CampoInspeccion.UBICACION])
    }

    @Test
    fun inspeccionCompleta() {
        val datos = DatosInspeccion(ResultadoInspeccion.CONFORME, "Equipo funcionando bien", tieneFoto = true, tieneUbicacion = true)
        assertTrue(ValidadorInspeccion.validar(datos).isEmpty())
    }

    // ---------- Encargo del administrador ----------

    @Test
    fun encargoIncompleto() {
        val errores = ValidadorAsignacion.validar(null, null, "")
        assertEquals("Elige el ticket a fiscalizar", errores[CampoAsignacion.TICKET])
        assertEquals("Elige un inspector", errores[CampoAsignacion.INSPECTOR])
        assertTrue(CampoAsignacion.MOTIVO in errores)
    }

    @Test
    fun encargoCompleto() {
        assertTrue(ValidadorAsignacion.validar("t-1", "inspector@tactech.cl", "Reclamo del cliente").isEmpty())
    }
}

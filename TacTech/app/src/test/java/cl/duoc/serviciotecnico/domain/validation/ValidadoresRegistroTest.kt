package cl.duoc.serviciotecnico.domain.validation

import cl.duoc.serviciotecnico.domain.model.PreguntasSeguridad
import cl.duoc.serviciotecnico.domain.model.Rol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Capa DOMINIO: reglas del registro publico y del cambio de la clave temporal. */
class ValidadoresRegistroTest {

    private val pregunta = PreguntasSeguridad.opciones.first()

    private fun datos(
        rol: Rol = Rol.CLIENTE,
        empresaId: Long? = 1,
        clave: String = "clave123",
        confirmacion: String = "clave123",
        pregunta: String = this.pregunta,
        respuesta: String = "Rex"
    ) = DatosRegistro("Ana Perez", "ana@clinica.cl", clave, confirmacion, rol, empresaId, pregunta, respuesta)

    @Test
    fun registroCompletoEsValido() {
        assertTrue(ValidadorRegistro.validar(datos()).isEmpty())
    }

    @Test
    fun soloElClienteNecesitaEmpresa() {
        assertEquals("Elige la empresa a la que perteneces", ValidadorRegistro.validar(datos(empresaId = null))[CampoRegistro.EMPRESA])
        // Tecnicos, inspectores y administradores no pertenecen a una empresa cliente
        assertTrue(ValidadorRegistro.validar(datos(rol = Rol.TECNICO, empresaId = null)).isEmpty())
        assertTrue(ValidadorRegistro.validar(datos(rol = Rol.INSPECTOR, empresaId = null)).isEmpty())
    }

    @Test
    fun exigePreguntaRespuestaYClavesIguales() {
        val errores = ValidadorRegistro.validar(datos(pregunta = "", respuesta = "x", confirmacion = "otra123"))
        assertEquals("Elige una pregunta de seguridad", errores[CampoRegistro.PREGUNTA])
        assertTrue(CampoRegistro.RESPUESTA in errores)
        assertTrue(CampoRegistro.CONFIRMACION in errores)
        assertTrue(CampoRegistro.CLAVE in ValidadorRegistro.validar(datos(clave = "123", confirmacion = "123")))
    }

    @Test
    fun laClaveNuevaDebeSerDistintaDeLaTemporal() {
        assertTrue(ValidadorCambioClave.validar("temp123", "mia1234", "mia1234").isEmpty())
        assertEquals(
            "Debe ser distinta de la contraseña temporal",
            ValidadorCambioClave.validar("temp123", "temp123", "temp123")[CampoCambioClave.NUEVA]
        )
        val vacios = ValidadorCambioClave.validar("", "123", "456")
        assertTrue(CampoCambioClave.TEMPORAL in vacios)
        assertTrue(CampoCambioClave.NUEVA in vacios)
        assertTrue(CampoCambioClave.CONFIRMACION in vacios)
        assertFalse(CampoCambioClave.NUEVA in ValidadorCambioClave.validar("", "mia1234", "mia1234"))
    }
}

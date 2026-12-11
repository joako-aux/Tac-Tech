package com.example.tactech_backend.service;

import com.example.tactech_backend.dto.FotoPerfilRequest;
import com.example.tactech_backend.dto.LoginRequest;
import com.example.tactech_backend.dto.PerfilRequest;
import com.example.tactech_backend.dto.RegistroRequest;
import com.example.tactech_backend.entity.EstadoCuenta;
import com.example.tactech_backend.entity.FotoUsuario;
import com.example.tactech_backend.exception.PermisoDenegadoException;
import com.example.tactech_backend.exception.RecursoNoEncontradoException;
import com.example.tactech_backend.repository.FotoUsuarioRepository;
import com.example.tactech_backend.dto.UsuarioDto;
import com.example.tactech_backend.dto.UsuarioRequest;
import com.example.tactech_backend.entity.Rol;
import com.example.tactech_backend.entity.Usuario;
import com.example.tactech_backend.exception.ReglaNegocioException;
import com.example.tactech_backend.repository.InspeccionRepository;
import com.example.tactech_backend.repository.SolicitudRepository;
import com.example.tactech_backend.repository.TicketRepository;
import com.example.tactech_backend.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Base64;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Alta de usuarios por el administrador: la pregunta de seguridad es obligatoria para cualquier rol. */
@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;
    @Mock
    private TicketRepository ticketRepository;
    @Mock
    private SolicitudRepository solicitudRepository;
    @Mock
    private InspeccionRepository inspeccionRepository;
    @Mock
    private EmpresaService empresaService;
    @Mock
    private FotoUsuarioRepository fotoUsuarioRepository;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    private UsuarioService servicio() {
        return new UsuarioService(usuarioRepository, ticketRepository, solicitudRepository,
                inspeccionRepository, empresaService, passwordEncoder, fotoUsuarioRepository);
    }

    private UsuarioRequest inspector(String pregunta, String respuesta) {
        return new UsuarioRequest("Inspector Dos", "inspector2@tactech.cl", "clave123", Rol.INSPECTOR, true, null,
                pregunta, respuesta, null, null);
    }

    @Test
    void crearSinPreguntaDeSeguridadSeRechaza() {
        assertThrows(ReglaNegocioException.class, () -> servicio().crear(inspector(null, null)));
        assertThrows(ReglaNegocioException.class, () -> servicio().crear(inspector("¿En que ciudad naciste?", " ")));
    }

    @Test
    void crearUnInspectorGuardaLaRespuestaCifrada() {
        when(usuarioRepository.existsByCorreoIgnoreCase("inspector2@tactech.cl")).thenReturn(false);
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));

        UsuarioDto creado = servicio().crear(inspector("¿En que ciudad naciste?", "  Santiago "));

        ArgumentCaptor<Usuario> guardado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(guardado.capture());
        assertEquals("INSPECTOR", creado.getRol().toString());
        assertEquals("¿En que ciudad naciste?", guardado.getValue().getPreguntaSeguridad());
        // Cifrada con BCrypt y comparada sin mayusculas ni espacios
        assertTrue(passwordEncoder.matches("santiago", guardado.getValue().getRespuestaSeguridad()));
    }

    @Test
    void editarSinRespuestaNoCambiaLaPregunta() {
        Usuario existente = Usuario.builder().id(7L).nombre("Inspector Dos").correo("inspector2@tactech.cl")
                .clave("x").rol(Rol.INSPECTOR).activo(true).build();
        when(usuarioRepository.findById(7L)).thenReturn(Optional.of(existente));

        assertThrows(ReglaNegocioException.class,
                () -> servicio().actualizar(7L, inspector("¿En que ciudad naciste?", null)));
    }

    // ---------------------------------------------------------------- Registro con aprobacion

    private Usuario usuario(long id, String correo, Rol rol) {
        return Usuario.builder().id(id).nombre("Nombre " + id).correo(correo)
                .clave(passwordEncoder.encode("clave123")).rol(rol).activo(true)
                .estadoCuenta(EstadoCuenta.ACTIVA).build();
    }

    private Usuario adminPrincipal() {
        Usuario admin = usuario(1, "admin@tactech.cl", Rol.ADMINISTRADOR);
        admin.setPrincipal(true);
        admin.setPuedeAprobar(true);
        return admin;
    }

    @Test
    void registroQuedaPendienteYNoPuedeIngresar() {
        when(usuarioRepository.existsByCorreoIgnoreCase("nuevo@tactech.cl")).thenReturn(false);
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));

        UsuarioDto dto = servicio().registrar(new RegistroRequest("Tecnico Nuevo", " Nuevo@tactech.cl ", "clave123",
                Rol.TECNICO, null, "¿En que ciudad naciste?", "Santiago"));

        assertEquals(EstadoCuenta.PENDIENTE, dto.getEstadoCuenta());
        assertEquals("nuevo@tactech.cl", dto.getCorreo());
        assertFalse(dto.isClaveTemporal());

        Usuario pendiente = usuario(9, "nuevo@tactech.cl", Rol.TECNICO);
        pendiente.setEstadoCuenta(EstadoCuenta.PENDIENTE);
        when(usuarioRepository.findByCorreoIgnoreCase("nuevo@tactech.cl")).thenReturn(Optional.of(pendiente));
        PermisoDenegadoException e = assertThrows(PermisoDenegadoException.class,
                () -> servicio().login(new LoginRequest("nuevo@tactech.cl", "clave123")));
        assertEquals("Tu cuenta esta pendiente de aprobacion del administrador", e.getMessage());
    }

    @Test
    void registroConCorreoExistenteSeRechaza() {
        when(usuarioRepository.existsByCorreoIgnoreCase("admin@tactech.cl")).thenReturn(true);
        assertThrows(ReglaNegocioException.class, () -> servicio().registrar(new RegistroRequest("Otro Admin",
                "admin@tactech.cl", "clave123", Rol.ADMINISTRADOR, null, "¿En que ciudad naciste?", "Santiago")));
    }

    @Test
    void elPrincipalApruebaYRechaza() {
        Usuario pendiente = usuario(9, "nuevo@tactech.cl", Rol.TECNICO);
        pendiente.setEstadoCuenta(EstadoCuenta.PENDIENTE);
        when(usuarioRepository.findByCorreoIgnoreCase("admin@tactech.cl")).thenReturn(Optional.of(adminPrincipal()));
        when(usuarioRepository.findByEstadoCuentaOrderByIdAsc(EstadoCuenta.PENDIENTE)).thenReturn(List.of(pendiente));
        when(usuarioRepository.findById(9L)).thenReturn(Optional.of(pendiente));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));

        assertEquals(1, servicio().pendientes("admin@tactech.cl").size());
        assertEquals(EstadoCuenta.ACTIVA, servicio().aprobar(9L, "admin@tactech.cl").getEstadoCuenta());
        // Ya aprobada: no se puede rechazar
        assertThrows(ReglaNegocioException.class, () -> servicio().rechazar(9L, "admin@tactech.cl"));
    }

    @Test
    void rechazarBorraLaSolicitud() {
        Usuario pendiente = usuario(9, "nuevo@tactech.cl", Rol.CLIENTE);
        pendiente.setEstadoCuenta(EstadoCuenta.PENDIENTE);
        when(usuarioRepository.findByCorreoIgnoreCase("admin@tactech.cl")).thenReturn(Optional.of(adminPrincipal()));
        when(usuarioRepository.findById(9L)).thenReturn(Optional.of(pendiente));

        servicio().rechazar(9L, "admin@tactech.cl");

        verify(usuarioRepository).delete(pendiente);
    }

    @Test
    void unAdministradorSinPermisoNoApruebaNiOtorgaElPermiso() {
        Usuario admin2 = usuario(2, "admin2@tactech.cl", Rol.ADMINISTRADOR);
        when(usuarioRepository.findByCorreoIgnoreCase("admin2@tactech.cl")).thenReturn(Optional.of(admin2));

        assertThrows(PermisoDenegadoException.class, () -> servicio().pendientes("admin2@tactech.cl"));
        assertThrows(PermisoDenegadoException.class, () -> servicio().aprobar(9L, "admin2@tactech.cl"));

        // Darse el permiso a si mismo: solo el principal puede otorgarlo
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(admin2));
        UsuarioRequest pedido = new UsuarioRequest("Nombre 2", "admin2@tactech.cl", null, Rol.ADMINISTRADOR, true, null,
                null, null, true, "admin2@tactech.cl");
        assertThrows(PermisoDenegadoException.class, () -> servicio().actualizar(2L, pedido));
    }

    @Test
    void elPrincipalOtorgaElPermisoDeAprobar() {
        Usuario admin2 = usuario(2, "admin2@tactech.cl", Rol.ADMINISTRADOR);
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(admin2));
        when(usuarioRepository.findByCorreoIgnoreCase("admin@tactech.cl")).thenReturn(Optional.of(adminPrincipal()));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));

        UsuarioDto dto = servicio().actualizar(2L, new UsuarioRequest("Nombre 2", "admin2@tactech.cl", null,
                Rol.ADMINISTRADOR, true, null, null, null, true, "admin@tactech.cl"));

        assertTrue(dto.isPuedeAprobar());
        assertFalse(dto.isClaveTemporal());
    }

    @Test
    void elPrincipalNoSeEliminaNiSeDesactivaNiCambiaDeRol() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(adminPrincipal()));

        assertThrows(ReglaNegocioException.class, () -> servicio().eliminar(1L));
        assertThrows(ReglaNegocioException.class, () -> servicio().actualizar(1L, new UsuarioRequest("Administrador",
                "admin@tactech.cl", null, Rol.ADMINISTRADOR, false, null, null, null, null, null)));
        assertThrows(ReglaNegocioException.class, () -> servicio().actualizar(1L, new UsuarioRequest("Administrador",
                "admin@tactech.cl", null, Rol.TECNICO, true, null, null, null, null, null)));
    }

    // ---------------------------------------------------------------- Clave temporal

    @Test
    void laClaveQuePoneElAdminEsTemporalYSeReemplazaEnElPerfil() {
        Usuario tecnico = usuario(3, "tecnico@tactech.cl", Rol.TECNICO);
        when(usuarioRepository.findById(3L)).thenReturn(Optional.of(tecnico));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));

        UsuarioDto dto = servicio().actualizar(3L, new UsuarioRequest("Nombre 3", "tecnico@tactech.cl", "temporal1",
                Rol.TECNICO, true, null, null, null, null, null));
        assertTrue(dto.isClaveTemporal());

        when(usuarioRepository.findByCorreoIgnoreCase("tecnico@tactech.cl")).thenReturn(Optional.of(tecnico));
        // Solo cambiar el nombre no basta: debe reemplazar la clave temporal
        assertThrows(ReglaNegocioException.class, () -> servicio().actualizarPerfil(
                new PerfilRequest("tecnico@tactech.cl", "temporal1", "Nombre 3", null, null, null)));

        UsuarioDto propia = servicio().actualizarPerfil(
                new PerfilRequest("tecnico@tactech.cl", "temporal1", "Nombre 3", "propia123", null, null));
        assertFalse(propia.isClaveTemporal());
        assertTrue(passwordEncoder.matches("propia123", tecnico.getClave()));
    }

    // ---------------------------------------------------------------- Foto de perfil

    @Test
    void fotoDePerfilSeGuardaSeLeeYSeQuita() {
        Usuario cliente = usuario(4, "cliente@tactech.cl", Rol.CLIENTE);
        when(usuarioRepository.findByCorreoIgnoreCase("cliente@tactech.cl")).thenReturn(Optional.of(cliente));
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));
        byte[] jpeg = {(byte) 0xFF, (byte) 0xD8, 1, 2, 3};

        UsuarioDto dto = servicio().guardarFoto(new FotoPerfilRequest("cliente@tactech.cl",
                Base64.getEncoder().encodeToString(jpeg)));

        assertNotNull(dto.getFotoActualizada());
        ArgumentCaptor<FotoUsuario> foto = ArgumentCaptor.forClass(FotoUsuario.class);
        verify(fotoUsuarioRepository).save(foto.capture());
        assertArrayEquals(jpeg, foto.getValue().getImagen());

        when(fotoUsuarioRepository.findById(4L)).thenReturn(Optional.of(foto.getValue()));
        assertArrayEquals(jpeg, servicio().foto("cliente@tactech.cl"));

        assertNull(servicio().quitarFoto("cliente@tactech.cl").getFotoActualizada());
        verify(fotoUsuarioRepository).deleteById(4L);
    }

    @Test
    void fotoInvalidaOInexistente() {
        Usuario cliente = usuario(4, "cliente@tactech.cl", Rol.CLIENTE);
        when(usuarioRepository.findByCorreoIgnoreCase("cliente@tactech.cl")).thenReturn(Optional.of(cliente));

        assertThrows(ReglaNegocioException.class,
                () -> servicio().guardarFoto(new FotoPerfilRequest("cliente@tactech.cl", "no es base64 !!")));
        when(fotoUsuarioRepository.findById(4L)).thenReturn(Optional.empty());
        assertThrows(RecursoNoEncontradoException.class, () -> servicio().foto("cliente@tactech.cl"));
    }
}

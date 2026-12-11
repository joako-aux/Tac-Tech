package com.example.tactech_backend.service;

import com.example.tactech_backend.dto.LoginRequest;
import com.example.tactech_backend.dto.PerfilRequest;
import com.example.tactech_backend.dto.PreguntaDto;
import com.example.tactech_backend.dto.RecuperarClaveRequest;
import com.example.tactech_backend.dto.UsuarioDto;
import com.example.tactech_backend.dto.UsuarioRequest;
import com.example.tactech_backend.entity.Empresa;
import com.example.tactech_backend.entity.Rol;
import com.example.tactech_backend.entity.Usuario;
import com.example.tactech_backend.exception.CredencialesInvalidasException;
import com.example.tactech_backend.exception.RecursoNoEncontradoException;
import com.example.tactech_backend.exception.ReglaNegocioException;
import com.example.tactech_backend.repository.InspeccionRepository;
import com.example.tactech_backend.repository.SolicitudRepository;
import com.example.tactech_backend.repository.TicketRepository;
import com.example.tactech_backend.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.tactech_backend.dto.FotoPerfilRequest;
import com.example.tactech_backend.dto.RegistroRequest;
import com.example.tactech_backend.entity.EstadoCuenta;
import com.example.tactech_backend.entity.FotoUsuario;
import com.example.tactech_backend.exception.PermisoDenegadoException;
import com.example.tactech_backend.repository.FotoUsuarioRepository;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Locale;

/**
 * Gestion de usuarios de los 4 roles. Solo el administrador crea usuarios (no hay registro
 * publico) y siempre con pregunta de seguridad. Cada persona puede recuperar su contraseña
 * con esa pregunta y modificar su propio perfil.
 */
@Service
@RequiredArgsConstructor
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final TicketRepository ticketRepository;
    private final SolicitudRepository solicitudRepository;
    private final InspeccionRepository inspeccionRepository;
    private final EmpresaService empresaService;
    private final PasswordEncoder passwordEncoder;
    private final FotoUsuarioRepository fotoUsuarioRepository;

    /** Tamaño maximo de la foto de perfil ya comprimida (la app la deja en ~100 KB). */
    static final int MAX_BYTES_FOTO = 2 * 1024 * 1024;

    /** @param rol filtro opcional: TECNICO, CLIENTE o ADMINISTRADOR */
    @Transactional(readOnly = true)
    public List<UsuarioDto> listar(Rol rol) {
        List<Usuario> usuarios = rol == null
                ? usuarioRepository.findAllByOrderByNombreAsc()
                : usuarioRepository.findByRolOrderByNombreAsc(rol);
        // Los registros pendientes no son usuarios todavia: se ven en "Solicitudes de cuenta"
        return usuarios.stream().filter(u -> !u.estaPendiente()).map(this::aDto).toList();
    }

    @Transactional(readOnly = true)
    public UsuarioDto obtener(Long id) {
        return aDto(buscar(id));
    }

    @Transactional
    public UsuarioDto crear(UsuarioRequest datos) {
        if (datos.getClave() == null || datos.getClave().isBlank()) {
            throw new ReglaNegocioException("La clave es obligatoria al crear un usuario");
        }
        if (vacio(datos.getPreguntaSeguridad()) || vacio(datos.getRespuestaSeguridad())) {
            throw new ReglaNegocioException("La pregunta de seguridad y su respuesta son obligatorias al crear un usuario");
        }
        if (usuarioRepository.existsByCorreoIgnoreCase(datos.getCorreo().trim())) {
            throw new ReglaNegocioException("Ya existe un usuario con el correo " + datos.getCorreo());
        }
        Usuario usuario = new Usuario();
        usuario.setActivo(true);
        usuario.setEstadoCuenta(EstadoCuenta.ACTIVA);
        aplicar(usuario, datos);
        usuario.setClave(passwordEncoder.encode(datos.getClave()));
        // La clave la eligio el administrador: el usuario debe reemplazarla al ingresar
        usuario.setClaveTemporal(true);
        aplicarPregunta(usuario, datos.getPreguntaSeguridad(), datos.getRespuestaSeguridad());
        aplicarPermisoAprobar(usuario, datos);
        return aDto(usuarioRepository.save(usuario));
    }

    @Transactional
    public UsuarioDto actualizar(Long id, UsuarioRequest datos) {
        Usuario usuario = buscar(id);
        if (usuarioRepository.existsByCorreoIgnoreCaseAndIdNot(datos.getCorreo().trim(), id)) {
            throw new ReglaNegocioException("Ya existe otro usuario con el correo " + datos.getCorreo());
        }
        if (usuario.esPrincipal()) {
            if (datos.getRol() != Rol.ADMINISTRADOR) {
                throw new ReglaNegocioException("El administrador principal no puede cambiar de rol");
            }
            if (Boolean.FALSE.equals(datos.getActivo())) {
                throw new ReglaNegocioException("El administrador principal no se puede desactivar");
            }
        }
        aplicar(usuario, datos);
        // Solo se cambia la clave si viene una nueva; la que pone el administrador es temporal
        if (datos.getClave() != null && !datos.getClave().isBlank()) {
            usuario.setClave(passwordEncoder.encode(datos.getClave()));
            usuario.setClaveTemporal(true);
        }
        aplicarPermisoAprobar(usuario, datos);
        // La pregunta solo cambia si el administrador escribe una nueva (siempre con respuesta)
        if (!vacio(datos.getPreguntaSeguridad())) {
            if (vacio(datos.getRespuestaSeguridad())) {
                throw new ReglaNegocioException("Para cambiar la pregunta de seguridad debes escribir su respuesta");
            }
            aplicarPregunta(usuario, datos.getPreguntaSeguridad(), datos.getRespuestaSeguridad());
        }
        return aDto(usuarioRepository.save(usuario));
    }

    /** No se borra a quien tiene historial: se sugiere desactivarlo para no perder la trazabilidad. */
    @Transactional
    public void eliminar(Long id) {
        Usuario usuario = buscar(id);
        if (usuario.esPrincipal()) {
            throw new ReglaNegocioException("El administrador principal no se puede eliminar");
        }
        if (ticketRepository.existsByTecnico_Id(id) || solicitudRepository.existsByCliente_Id(id)
                || inspeccionRepository.existsByInspector_Id(id)) {
            throw new ReglaNegocioException("El usuario tiene tickets, solicitudes o inspecciones asociadas; desactivalo en vez de eliminarlo");
        }
        fotoUsuarioRepository.deleteById(id);
        usuarioRepository.delete(usuario);
    }

    /** Compara la clave con el hash BCrypt. El mismo error para correo o clave mala: no revela cual fallo. */
    @Transactional(readOnly = true)
    public UsuarioDto login(LoginRequest datos) {
        Usuario usuario = usuarioRepository.findByCorreoIgnoreCase(datos.getCorreo().trim())
                .filter(Usuario::isActivo)
                .orElseThrow(CredencialesInvalidasException::new);
        if (!passwordEncoder.matches(datos.getClave(), usuario.getClave())) {
            throw new CredencialesInvalidasException();
        }
        // Se revisa despues de la clave: asi no se revela si un correo existe
        if (usuario.estaPendiente()) {
            throw new PermisoDenegadoException("Tu cuenta esta pendiente de aprobacion del administrador");
        }
        return aDto(usuario);
    }

    // ---------------------------------------------------------------- Registro publico

    /** Cualquier persona pide una cuenta; queda PENDIENTE hasta que un administrador la apruebe. */
    @Transactional
    public UsuarioDto registrar(RegistroRequest datos) {
        String correo = datos.getCorreo().trim().toLowerCase(Locale.ROOT);
        if (usuarioRepository.existsByCorreoIgnoreCase(correo)) {
            throw new ReglaNegocioException("Ya existe una cuenta o una solicitud con el correo " + correo);
        }
        Usuario usuario = new Usuario();
        usuario.setActivo(true);
        usuario.setEstadoCuenta(EstadoCuenta.PENDIENTE);
        usuario.setClaveTemporal(false);
        aplicar(usuario, new UsuarioRequest(datos.getNombre(), correo, null, datos.getRol(), true,
                datos.getEmpresaId(), null, null, null, null));
        usuario.setClave(passwordEncoder.encode(datos.getClave()));
        aplicarPregunta(usuario, datos.getPreguntaSeguridad(), datos.getRespuestaSeguridad());
        return aDto(usuarioRepository.save(usuario));
    }

    /** Solicitudes de cuenta por aprobar. Solo para administradores con permiso. */
    @Transactional(readOnly = true)
    public List<UsuarioDto> pendientes(String aprobador) {
        verificarAprobador(aprobador);
        return usuarioRepository.findByEstadoCuentaOrderByIdAsc(EstadoCuenta.PENDIENTE).stream().map(this::aDto).toList();
    }

    @Transactional
    public UsuarioDto aprobar(Long id, String aprobador) {
        verificarAprobador(aprobador);
        Usuario usuario = buscarPendiente(id);
        usuario.setEstadoCuenta(EstadoCuenta.ACTIVA);
        return aDto(usuarioRepository.save(usuario));
    }

    /** Rechazar borra la solicitud: el correo queda libre para registrarse otra vez. */
    @Transactional
    public void rechazar(Long id, String aprobador) {
        verificarAprobador(aprobador);
        usuarioRepository.delete(buscarPendiente(id));
    }

    private Usuario buscarPendiente(Long id) {
        Usuario usuario = buscar(id);
        if (!usuario.estaPendiente()) {
            throw new ReglaNegocioException("Esa cuenta ya no esta pendiente de aprobacion");
        }
        return usuario;
    }

    private void verificarAprobador(String correo) {
        boolean puede = correo != null && usuarioRepository.findByCorreoIgnoreCase(correo.trim())
                .map(Usuario::puedeAprobarUsuarios)
                .orElse(false);
        if (!puede) {
            throw new PermisoDenegadoException("No tienes permiso para aprobar usuarios");
        }
    }

    /**
     * El permiso de aprobar solo existe para administradores y solo lo otorga o quita el
     * administrador principal. El principal siempre lo tiene.
     */
    private void aplicarPermisoAprobar(Usuario usuario, UsuarioRequest datos) {
        if (usuario.getRol() != Rol.ADMINISTRADOR) {
            usuario.setPuedeAprobar(false);
            return;
        }
        if (usuario.esPrincipal()) {
            usuario.setPuedeAprobar(true);
            return;
        }
        if (datos.getPuedeAprobar() == null) {
            return;
        }
        boolean otorgaElPrincipal = datos.getOtorgadoPor() != null && usuarioRepository
                .findByCorreoIgnoreCase(datos.getOtorgadoPor().trim())
                .map(Usuario::esPrincipal)
                .orElse(false);
        if (!otorgaElPrincipal) {
            throw new PermisoDenegadoException("Solo el administrador principal puede otorgar el permiso de aprobar usuarios");
        }
        usuario.setPuedeAprobar(datos.getPuedeAprobar());
    }

    // ---------------------------------------------------------------- Foto de perfil

    /** La sube cada usuario cuando quiere (no requiere aprobacion). */
    @Transactional
    public UsuarioDto guardarFoto(FotoPerfilRequest datos) {
        Usuario usuario = buscarActivoPorCorreo(datos.getCorreo());
        byte[] imagen;
        try {
            imagen = Base64.getDecoder().decode(datos.getFotoBase64().trim());
        } catch (IllegalArgumentException e) {
            throw new ReglaNegocioException("La foto no tiene un formato valido");
        }
        if (imagen.length == 0 || imagen.length > MAX_BYTES_FOTO) {
            throw new ReglaNegocioException("La foto debe pesar menos de 2 MB");
        }
        LocalDateTime ahora = LocalDateTime.now();
        fotoUsuarioRepository.save(new FotoUsuario(usuario.getId(), imagen, ahora));
        usuario.setFotoActualizada(ahora);
        return aDto(usuarioRepository.save(usuario));
    }

    @Transactional
    public UsuarioDto quitarFoto(String correo) {
        Usuario usuario = buscarActivoPorCorreo(correo);
        fotoUsuarioRepository.deleteById(usuario.getId());
        usuario.setFotoActualizada(null);
        return aDto(usuarioRepository.save(usuario));
    }

    /** Bytes JPEG de la foto, o 404 si el usuario no tiene. */
    @Transactional(readOnly = true)
    public byte[] foto(String correo) {
        Usuario usuario = buscarActivoPorCorreo(correo);
        return fotoUsuarioRepository.findById(usuario.getId())
                .map(FotoUsuario::getImagen)
                .orElseThrow(() -> new RecursoNoEncontradoException("El usuario no tiene foto de perfil"));
    }

    // ---------------------------------------------------------------- Cuenta propia

    /** Paso 1 de la recuperacion: devuelve la pregunta de la cuenta. */
    @Transactional(readOnly = true)
    public PreguntaDto preguntaDe(String correo) {
        Usuario usuario = buscarActivoPorCorreo(correo);
        if (usuario.getPreguntaSeguridad() == null || usuario.getRespuestaSeguridad() == null) {
            throw new ReglaNegocioException("La cuenta no tiene pregunta de seguridad; pide al administrador que cambie tu clave");
        }
        return new PreguntaDto(usuario.getPreguntaSeguridad());
    }

    /** Paso 2: si la respuesta coincide con el hash guardado, se reemplaza la contraseña. */
    @Transactional
    public void recuperarClave(RecuperarClaveRequest datos) {
        Usuario usuario = buscarActivoPorCorreo(datos.getCorreo());
        if (usuario.getRespuestaSeguridad() == null
                || !passwordEncoder.matches(normalizar(datos.getRespuesta()), usuario.getRespuestaSeguridad())) {
            throw new CredencialesInvalidasException("La respuesta de seguridad no es correcta");
        }
        usuario.setClave(passwordEncoder.encode(datos.getClaveNueva()));
        usuario.setClaveTemporal(false);
        usuarioRepository.save(usuario);
    }

    /** "Mi perfil": exige la clave actual; el correo no cambia porque es el usuario de ingreso. */
    @Transactional
    public UsuarioDto actualizarPerfil(PerfilRequest datos) {
        Usuario usuario = usuarioRepository.findByCorreoIgnoreCase(datos.getCorreo().trim())
                .filter(Usuario::isActivo)
                .orElseThrow(CredencialesInvalidasException::new);
        if (!passwordEncoder.matches(datos.getClaveActual(), usuario.getClave())) {
            throw new CredencialesInvalidasException("La clave actual no es correcta");
        }
        usuario.setNombre(datos.getNombre().trim());
        if (datos.getClaveNueva() != null && !datos.getClaveNueva().isBlank()) {
            if (datos.getClaveNueva().length() < 6) {
                throw new ReglaNegocioException("La nueva clave debe tener al menos 6 caracteres");
            }
            usuario.setClave(passwordEncoder.encode(datos.getClaveNueva()));
            // Ya eligio su propia clave
            usuario.setClaveTemporal(false);
        } else if (Boolean.TRUE.equals(usuario.getClaveTemporal())) {
            throw new ReglaNegocioException("Debes reemplazar la clave temporal por una nueva");
        }
        if (datos.getPreguntaSeguridad() != null && !datos.getPreguntaSeguridad().isBlank()) {
            if (datos.getRespuestaSeguridad() == null || datos.getRespuestaSeguridad().isBlank()) {
                throw new ReglaNegocioException("Para cambiar la pregunta debes escribir su respuesta");
            }
            usuario.setPreguntaSeguridad(datos.getPreguntaSeguridad().trim());
            usuario.setRespuestaSeguridad(passwordEncoder.encode(normalizar(datos.getRespuestaSeguridad())));
        }
        return aDto(usuarioRepository.save(usuario));
    }

    private Usuario buscarActivoPorCorreo(String correo) {
        return usuarioRepository.findByCorreoIgnoreCase(correo.trim())
                .filter(Usuario::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe una cuenta activa con el correo " + correo));
    }

    /** Guarda la pregunta en texto y la respuesta normalizada y cifrada con BCrypt. */
    private void aplicarPregunta(Usuario usuario, String pregunta, String respuesta) {
        usuario.setPreguntaSeguridad(pregunta.trim());
        usuario.setRespuestaSeguridad(passwordEncoder.encode(normalizar(respuesta)));
    }

    private static boolean vacio(String texto) {
        return texto == null || texto.isBlank();
    }

    /** La respuesta se compara sin importar mayusculas ni espacios al inicio o al final. */
    private static String normalizar(String respuesta) {
        return respuesta.trim().toLowerCase(Locale.ROOT);
    }

    /** Tecnico activo con ese correo, o error 409. Lo usa la confirmacion de solicitudes. */
    @Transactional(readOnly = true)
    public Usuario buscarTecnicoActivo(String correo) {
        return usuarioRepository.findByCorreoIgnoreCase(correo.trim())
                .filter(u -> u.getRol() == Rol.TECNICO && u.isActivo())
                .orElseThrow(() -> new ReglaNegocioException("No existe un tecnico activo con el correo " + correo));
    }

    private void aplicar(Usuario usuario, UsuarioRequest datos) {
        usuario.setNombre(datos.getNombre().trim());
        usuario.setCorreo(datos.getCorreo().trim().toLowerCase());
        usuario.setRol(datos.getRol());
        if (datos.getActivo() != null) {
            usuario.setActivo(datos.getActivo());
        }
        // Regla: un cliente pertenece a una empresa; los demas roles no
        if (datos.getRol() == Rol.CLIENTE) {
            if (datos.getEmpresaId() == null) {
                throw new ReglaNegocioException("Un usuario cliente debe pertenecer a una empresa");
            }
            Empresa empresa = empresaService.buscar(datos.getEmpresaId());
            usuario.setEmpresa(empresa);
        } else {
            usuario.setEmpresa(null);
        }
    }

    private Usuario buscar(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el usuario " + id));
    }

    UsuarioDto aDto(Usuario u) {
        Empresa e = u.getEmpresa();
        return new UsuarioDto(
                u.getId(), u.getNombre(), u.getCorreo(), u.getRol(), u.isActivo(),
                e != null ? e.getId() : null,
                e != null ? e.getNombre() : null,
                u.getPreguntaSeguridad(),
                u.estaPendiente() ? EstadoCuenta.PENDIENTE : EstadoCuenta.ACTIVA,
                u.esPrincipal(),
                u.puedeAprobarUsuarios(),
                Boolean.TRUE.equals(u.getClaveTemporal()),
                u.getFotoActualizada() != null ? u.getFotoActualizada().toString() : null
        );
    }
}

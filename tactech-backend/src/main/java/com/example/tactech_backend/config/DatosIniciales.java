package com.example.tactech_backend.config;

import com.example.tactech_backend.entity.Empresa;
import com.example.tactech_backend.entity.EstadoCuenta;
import com.example.tactech_backend.entity.Rol;
import com.example.tactech_backend.entity.Usuario;
import com.example.tactech_backend.repository.EmpresaRepository;
import com.example.tactech_backend.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Crea una empresa y los usuarios de prueba (uno por rol) la primera vez que arranca el servicio.
 * Son los mismos que la app acepta sin conexion (SesionRepository).
 * Todos tienen la pregunta de seguridad de prueba, para demostrar la recuperacion de contraseña.
 */
@Slf4j
@Component
@Order(2)
@RequiredArgsConstructor
public class DatosIniciales implements CommandLineRunner {

    private final UsuarioRepository usuarioRepository;
    private final EmpresaRepository empresaRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        Empresa clinica = empresaRepository.findAllByOrderByNombreAsc().stream()
                .filter(e -> e.getRut().equals("76123456-0"))
                .findFirst()
                .orElseGet(() -> empresaRepository.save(Empresa.builder()
                        .nombre("Clinica Las Condes")
                        .rut("76123456-0")
                        .direccion("Estoril 450, Las Condes")
                        .telefono("+56222104000")
                        .build()));

        crearSiNoExiste("Administrador", "admin@tactech.cl", "admin123", Rol.ADMINISTRADOR, null);
        crearSiNoExiste("Tecnico Demo", "tecnico@tactech.cl", "tecnico123", Rol.TECNICO, null);
        crearSiNoExiste("Tecnico Dos", "tecnico2@tactech.cl", "tecnico123", Rol.TECNICO, null);
        crearSiNoExiste("Cliente Demo", "cliente@tactech.cl", "cliente123", Rol.CLIENTE, clinica);
        crearSiNoExiste("Inspector Demo", "inspector@tactech.cl", "inspector123", Rol.INSPECTOR, null);

        // El administrador de la empresa es el principal: no se elimina y aprueba los registros
        usuarioRepository.findByCorreoIgnoreCase(ADMIN_PRINCIPAL).ifPresent(admin -> {
            if (!admin.esPrincipal() || !Boolean.TRUE.equals(admin.getPuedeAprobar())) {
                admin.setPrincipal(true);
                admin.setPuedeAprobar(true);
                admin.setEstadoCuenta(EstadoCuenta.ACTIVA);
                admin.setActivo(true);
                usuarioRepository.save(admin);
                log.info("Administrador principal: {}", ADMIN_PRINCIPAL);
            }
        });
    }

    /** Administrador principal (no se puede eliminar ni desactivar). */
    static final String ADMIN_PRINCIPAL = "admin@tactech.cl";

    /** Pregunta y respuesta de los usuarios de prueba. */
    static final String PREGUNTA_DEMO = "¿Cual es el nombre de la empresa?";
    static final String RESPUESTA_DEMO = "tactech";

    private void crearSiNoExiste(String nombre, String correo, String clave, Rol rol, Empresa empresa) {
        var existente = usuarioRepository.findByCorreoIgnoreCase(correo);
        if (existente.isPresent()) {
            // Usuarios creados antes de existir la pregunta de seguridad: se les agrega la de prueba
            Usuario usuario = existente.get();
            if (usuario.getPreguntaSeguridad() == null) {
                usuario.setPreguntaSeguridad(PREGUNTA_DEMO);
                usuario.setRespuestaSeguridad(passwordEncoder.encode(RESPUESTA_DEMO));
                usuarioRepository.save(usuario);
            }
            return;
        }
        usuarioRepository.save(Usuario.builder()
                .nombre(nombre)
                .correo(correo)
                .clave(passwordEncoder.encode(clave))
                .rol(rol)
                .activo(true)
                .empresa(empresa)
                .preguntaSeguridad(PREGUNTA_DEMO)
                .respuestaSeguridad(passwordEncoder.encode(RESPUESTA_DEMO))
                .estadoCuenta(EstadoCuenta.ACTIVA)
                .claveTemporal(false)
                .build());
        log.info("Usuario de prueba creado: {} ({})", correo, rol);
    }
}

package com.example.tactech_backend.controller;

import com.example.tactech_backend.dto.CorreoRequest;
import com.example.tactech_backend.dto.LoginRequest;
import com.example.tactech_backend.dto.PerfilRequest;
import com.example.tactech_backend.dto.PreguntaDto;
import com.example.tactech_backend.dto.RecuperarClaveRequest;
import com.example.tactech_backend.dto.RegistroRequest;
import com.example.tactech_backend.dto.UsuarioDto;
import com.example.tactech_backend.service.UsuarioService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UsuarioService usuarioService;

    /** 200 con el usuario y su rol; 401 si las credenciales no son validas; 403 si la cuenta esta pendiente. */
    @PostMapping("/login")
    public UsuarioDto login(@Valid @RequestBody LoginRequest datos) {
        return usuarioService.login(datos);
    }

    /**
     * Registro publico (cualquier rol). 201 con la cuenta en estado PENDIENTE: no puede ingresar
     * hasta que un administrador la apruebe. 409 si el correo ya existe.
     */
    @PostMapping("/registro")
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioDto registro(@Valid @RequestBody RegistroRequest datos) {
        return usuarioService.registrar(datos);
    }

    /** Recuperar contraseña, paso 1: la pregunta de seguridad de la cuenta (404 si no existe). */
    @PostMapping("/pregunta")
    public PreguntaDto pregunta(@Valid @RequestBody CorreoRequest datos) {
        return usuarioService.preguntaDe(datos.getCorreo());
    }

    /** Recuperar contraseña, paso 2: 204 si la respuesta es correcta; 401 si no. */
    @PostMapping("/recuperar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void recuperar(@Valid @RequestBody RecuperarClaveRequest datos) {
        usuarioService.recuperarClave(datos);
    }

    /** Mi perfil: nombre, clave y pregunta de seguridad. 401 si la clave actual no coincide. */
    @PutMapping("/perfil")
    public UsuarioDto perfil(@Valid @RequestBody PerfilRequest datos) {
        return usuarioService.actualizarPerfil(datos);
    }
}

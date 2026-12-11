package com.example.tactech_backend.controller;

import com.example.tactech_backend.dto.FotoPerfilRequest;
import com.example.tactech_backend.dto.UsuarioDto;
import com.example.tactech_backend.dto.UsuarioRequest;
import com.example.tactech_backend.entity.Rol;
import com.example.tactech_backend.service.UsuarioService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Gestion de usuarios de los 4 roles (la hace el administrador), solicitudes de cuenta y foto de perfil. */
@RestController
@RequestMapping("/api/usuarios")
@RequiredArgsConstructor
public class UsuarioController {

    private final UsuarioService usuarioService;

    /** /api/usuarios?rol=TECNICO para listar solo tecnicos (ej: al asignar un ticket). */
    @GetMapping
    public List<UsuarioDto> listar(@RequestParam(required = false) Rol rol) {
        return usuarioService.listar(rol);
    }

    // ---------- Solicitudes de cuenta (registro publico) ----------

    /** Registros por aprobar. 403 si quien consulta no tiene el permiso. */
    @GetMapping("/pendientes")
    public List<UsuarioDto> pendientes(@RequestParam String aprobador) {
        return usuarioService.pendientes(aprobador);
    }

    @PostMapping("/{id}/aprobar")
    public UsuarioDto aprobar(@PathVariable Long id, @RequestParam String aprobador) {
        return usuarioService.aprobar(id, aprobador);
    }

    /** 204: la solicitud se borra y el correo queda libre. */
    @PostMapping("/{id}/rechazar")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void rechazar(@PathVariable Long id, @RequestParam String aprobador) {
        usuarioService.rechazar(id, aprobador);
    }

    // ---------- Foto de perfil (cada usuario la cambia sin aprobacion) ----------

    /** La imagen JPEG, para mostrarla con Coil desde la app. 404 si no tiene. */
    @GetMapping(value = "/foto", produces = MediaType.IMAGE_JPEG_VALUE)
    public byte[] foto(@RequestParam String correo) {
        return usuarioService.foto(correo);
    }

    @PutMapping("/foto")
    public UsuarioDto guardarFoto(@Valid @RequestBody FotoPerfilRequest datos) {
        return usuarioService.guardarFoto(datos);
    }

    @DeleteMapping("/foto")
    public UsuarioDto quitarFoto(@RequestParam String correo) {
        return usuarioService.quitarFoto(correo);
    }

    @GetMapping("/{id}")
    public UsuarioDto obtener(@PathVariable Long id) {
        return usuarioService.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioDto crear(@Valid @RequestBody UsuarioRequest datos) {
        return usuarioService.crear(datos);
    }

    @PutMapping("/{id}")
    public UsuarioDto actualizar(@PathVariable Long id, @Valid @RequestBody UsuarioRequest datos) {
        return usuarioService.actualizar(id, datos);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long id) {
        usuarioService.eliminar(id);
    }
}

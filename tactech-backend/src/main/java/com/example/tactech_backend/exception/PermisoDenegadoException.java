package com.example.tactech_backend.exception;

/**
 * La persona esta identificada pero no puede hacer esta accion: cuenta pendiente de aprobacion
 * o administrador sin permiso para aprobar usuarios. Se traduce a HTTP 403.
 */
public class PermisoDenegadoException extends RuntimeException {
    public PermisoDenegadoException(String mensaje) {
        super(mensaje);
    }
}

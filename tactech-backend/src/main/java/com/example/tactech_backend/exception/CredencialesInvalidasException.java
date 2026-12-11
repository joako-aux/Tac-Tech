package com.example.tactech_backend.exception;

/** Correo o clave incorrectos. Se traduce a HTTP 401. */
public class CredencialesInvalidasException extends RuntimeException {
    public CredencialesInvalidasException() {
        super("Correo o clave incorrectos");
    }

    /** Mensaje especifico, por ejemplo cuando la respuesta de seguridad no coincide. */
    public CredencialesInvalidasException(String mensaje) {
        super(mensaje);
    }
}

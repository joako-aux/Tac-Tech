package com.example.tactech_backend.entity;

/**
 * Estado de una cuenta. Quien se registra solo desde la app queda PENDIENTE hasta que un
 * administrador con permiso la apruebe. Las cuentas que crea el administrador nacen ACTIVA.
 * (Las filas antiguas tienen null y se consideran ACTIVA.)
 */
public enum EstadoCuenta {
    PENDIENTE,
    ACTIVA
}

package com.example.tactech_backend.entity;

public enum EstadoInspeccion {
    /** El administrador la encargo (urgencia o reclamo) y el inspector aun no va. */
    ASIGNADA,
    /** El inspector ya fiscalizo en terreno y registro el resultado. */
    REALIZADA
}

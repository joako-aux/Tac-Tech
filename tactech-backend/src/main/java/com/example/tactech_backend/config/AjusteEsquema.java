package com.example.tactech_backend.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Ajuste de la base de datos al arrancar (antes de crear los datos de prueba).
 *
 * Hibernate creo la columna usuarios.rol como ENUM de MySQL con los 3 roles originales,
 * y ddl-auto: update no modifica columnas existentes. Sin este ajuste, guardar un usuario
 * INSPECTOR fallaria con "Data truncated for column 'rol'". Se convierte a VARCHAR(20):
 * la instruccion se puede repetir en cada arranque sin efectos secundarios.
 */
@Slf4j
@Component
@Order(1)
@RequiredArgsConstructor
public class AjusteEsquema implements CommandLineRunner {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(String... args) {
        try {
            jdbcTemplate.execute("ALTER TABLE usuarios MODIFY rol VARCHAR(20) NOT NULL");
            log.info("Columna usuarios.rol lista para los 4 roles");
        } catch (Exception e) {
            log.warn("No se pudo ajustar la columna usuarios.rol: {}", e.getMessage());
        }
    }
}

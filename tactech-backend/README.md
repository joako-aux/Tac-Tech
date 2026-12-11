# tactech-backend

Microservicio de persistencia remota de **TacTech**. Centraliza en **MySQL** lo que la app
Android guarda offline (Room) y modela el flujo de los cuatro roles:

1. El **cliente** crea solicitudes, que nacen en `POR_CONFIRMAR`, y puede cancelarlas mientras
   sigan así.
2. El **administrador**:
   - gestiona usuarios y empresas;
   - **confirma** cada solicitud, creando el ticket asignado a un técnico, o la **rechaza**;
   - supervisa el estado de todas las tareas.
3. El **técnico** atiende sus tickets y sube el reporte con **foto y geolocalización**, ambas
   obligatorias.
4. El **inspector de área** fiscaliza en terreno: elige libremente un trabajo (o lo recibe
   asignado por el administrador ante una urgencia o reclamo), registra **su ubicación**, la
   **distancia** al lugar del reporte del técnico, el resultado, un comentario y una foto.

Cualquier persona puede **solicitar una cuenta** (queda pendiente hasta que un administrador la
apruebe), **recuperar su contraseña** con su pregunta de seguridad y **modificar su perfil**.

Integrantes: Moisés Fonseca, Joaquín Pérez y Carlos Lobos.

## Stack

| Elemento | Uso |
|---|---|
| Java 17 + Spring Boot 3.3 | Base del servicio |
| Gradle | Dependencias y ejecución |
| Spring Web | Controladores REST |
| Spring Data JPA + MySQL | Persistencia (`com.mysql.cj.jdbc.Driver`) |
| Lombok | `@Data`, `@Builder`, `@RequiredArgsConstructor`… |
| Spring Validation | `@NotBlank`, `@Size`, `@Pattern`, `@Email` en los DTO |
| Spring WebFlux / WebClient | Cliente HTTP reactivo (`/api/salud/verificar`) |
| spring-security-crypto | Hash BCrypt de las claves |

Toda la configuración está en `src/main/resources/application.yml` (no se usan `.properties`).

## Estructura

```
src/main/java/com/example/tactech_backend/
├── entity/        Tablas JPA: Empresa, Usuario, Solicitud, Equipo, Ticket, Guia, FotoGuia + enums
├── repository/    Interfaces JpaRepository (consultas derivadas del nombre del método)
├── service/       Lógica de negocio (reglas, upsert, mapeo entidad <-> DTO)
├── controller/    Endpoints REST
├── dto/           Objetos de entrada/salida validados
├── exception/     Excepciones propias + GlobalExceptionHandler (JSON de error único)
├── validation/    Anotación propia @RutValido (dígito verificador del RUT)
└── config/        BCrypt, WebClient y usuarios de prueba
```

Flujo de una petición: **controller → service → repository → MySQL**. El controlador no tiene
lógica: valida el DTO con `@Valid` y delega en el servicio.

## Cómo ejecutar (IntelliJ IDEA)

1. Tener MySQL corriendo en `localhost:3306` (XAMPP, MySQL Server o Workbench).
2. Crear la base una vez: ejecutar `database/crear_base_de_datos.sql`
   (`CREATE DATABASE tactech_db;`). Las tablas las crea Hibernate (`ddl-auto: update`).
3. Si tu usuario `root` tiene clave, defínela en la variable de entorno `DB_PASSWORD` (o cambia el valor por defecto de `password: ${DB_PASSWORD:}` en `application.yml`).
4. Abrir la carpeta `tactech-backend` en IntelliJ → *Open* → esperar que Gradle sincronice.
   Usar JDK 17 (*File → Project Structure → SDK*).
5. Ejecutar `TactechBackendApplication` (botón ▶) o `./gradlew bootRun`.
6. Probar en el navegador: <http://localhost:8080/api/salud>.

Al primer arranque se crean los usuarios de prueba:

| Correo | Clave | Rol |
|---|---|---|
| admin@tactech.cl | admin123 | ADMINISTRADOR |
| tecnico@tactech.cl | tecnico123 | TECNICO |
| tecnico2@tactech.cl | tecnico123 | TECNICO |
| cliente@tactech.cl | cliente123 | CLIENTE (empresa Clinica Las Condes, RUT 76123456-0) |

Pruebas unitarias: `./gradlew test` (reglas de `TicketService`, `SolicitudService`, `InspeccionService` y `UsuarioService` con Mockito, sin base de datos).
Peticiones de ejemplo: `docs/pruebas.http`.

## Despliegue en AWS (Learner Lab)

El servicio corre en una instancia **EC2** del AWS Academy Learner Lab, junto con su MySQL, y
la app lo consume en `http://44.215.178.124:8080/`.

| Elemento | Valor |
|---|---|
| Instancia | `tactech-backend` · Ubuntu Server 24.04 · t3.small · us-east-1 |
| IP fija | Elastic IP `44.215.178.124` (no cambia al apagar y encender) |
| Grupo de seguridad | `tactech-sg`: 8080 abierto a internet (la app); 22 (SSH) solo desde la IP del administrador; 3306 cerrado |
| Base de datos | MySQL 8 en la misma máquina, base `tactech_db`, usuario `tactech` (solo `localhost`) |
| Ejecución | Servicio `systemd` `tactech.service`: arranca solo al encender la instancia y se reinicia si falla |
| Configuración | Variables en `/etc/tactech.env` (`DB_URL`, `DB_USER`, `DB_PASSWORD`, `SHOW_SQL`), leídas por `application.yml` |

`application.yml` usa variables de entorno con valores por defecto
(`${DB_USER:root}`): en local funciona igual que antes (root sin clave) y en el servidor toma
los valores de `/etc/tactech.env`. La clave del servidor no queda en el repositorio.

**Uso diario:** Learner Lab → *Start Lab* (la instancia, MySQL y el backend encienden solos) →
probar <http://44.215.178.124:8080/api/salud> → al terminar, *End Lab*.

**Actualizar el backend:**

```bash
# En el PC (carpeta tactech-backend)
./gradlew clean bootJar
scp -i labsuser.pem build/libs/tactech-backend-0.0.1-SNAPSHOT.jar ubuntu@44.215.178.124:/home/ubuntu/app.jar

# En el servidor (ssh -i labsuser.pem ubuntu@44.215.178.124)
sudo mv ~/app.jar /opt/tactech/app.jar
sudo systemctl restart tactech
sudo journalctl -u tactech -n 50        # revisar el arranque
```

**Ver los datos guardados:** `mysql -u tactech -p tactech_db -e "SELECT titulo, estado FROM solicitudes;"`

## Endpoints

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/api/salud` | Estado del servicio |
| GET | `/api/salud/verificar` | Auto-verificación con WebClient |
| POST | `/api/auth/login` | Login → usuario y rol (401 si falla) |
| POST | `/api/auth/pregunta` | Recuperar contraseña, paso 1: devuelve la pregunta de la cuenta |
| POST | `/api/auth/recuperar` | Recuperar contraseña, paso 2: respuesta + nueva clave (204; 401 si no coincide) |
| PUT | `/api/auth/perfil` | Mi perfil: nombre, clave y pregunta (exige la clave actual; 409 si sigue con la clave temporal y no la cambia) |
| POST | `/api/auth/registro` | Solicitar cuenta (201): queda `PENDIENTE`; 409 si el correo ya existe |
| GET | `/api/usuarios/pendientes?aprobador=` | Solicitudes de cuenta por aprobar (403 sin permiso) |
| POST | `/api/usuarios/{id}/aprobar?aprobador=` | Aprobar: la cuenta pasa a `ACTIVA` (409 si ya no estaba pendiente) |
| POST | `/api/usuarios/{id}/rechazar?aprobador=` | Rechazar: la solicitud se borra (204) |
| GET | `/api/imagenes/{id}` | Imagen de una evidencia (`image/jpeg`; 404 si no existe). El id es el de la foto del reporte o el de la inspección |
| PUT | `/api/imagenes/{id}` | Subir o reemplazar la imagen de una evidencia `{imagenBase64}` (204; máx. 3 MB) |
| GET | `/api/usuarios/foto?correo=` | Foto de perfil (`image/jpeg`; 404 si no tiene) |
| PUT | `/api/usuarios/foto` | Subir la foto de perfil `{correo, fotoBase64}` (máx. 2 MB) |
| DELETE | `/api/usuarios/foto?correo=` | Quitar la foto de perfil |
| GET/POST | `/api/usuarios?rol=` | Listar (filtro opcional por rol) / crear usuarios de los 4 roles (exige pregunta y respuesta de seguridad) |
| GET/PUT/DELETE | `/api/usuarios/{id}` | Ver / actualizar / eliminar |
| GET/POST | `/api/empresas` | Listar / crear empresas (RUT validado) |
| GET/PUT/DELETE | `/api/empresas/{id}` | Ver / actualizar / eliminar |
| GET | `/api/solicitudes?estado=&cliente=` | Listar solicitudes |
| POST | `/api/solicitudes` | El cliente crea una solicitud (`POR_CONFIRMAR`) |
| PUT | `/api/solicitudes/{id}` | Upsert desde la app del cliente (409 si ya fue procesada) |
| PUT | `/api/solicitudes/{id}/cancelar` | El cliente la anula (solo `POR_CONFIRMAR`) |
| PUT | `/api/solicitudes/{id}/rechazar` | El administrador la rechaza con motivo |
| POST | `/api/solicitudes/{id}/confirmar` | El administrador crea el ticket y lo asigna a un técnico |
| GET/POST | `/api/equipos` | Listar / crear |
| GET/PUT/DELETE | `/api/equipos/{id}` | Ver / crear-o-actualizar / eliminar |
| GET | `/api/tickets?estado=&tecnico=&cliente=` | Listar; `estado` = `PENDIENTES`, `TERMINADOS` o un estado |
| GET | `/api/tickets/resumen` | Totales para el panel del administrador |
| POST | `/api/tickets` | Crear |
| GET/PUT/DELETE | `/api/tickets/{id}` | Ver / crear-o-actualizar / eliminar |
| PUT | `/api/tickets/{id}/estado` | Cambiar estado con reglas de negocio |
| GET | `/api/guias?ticketId=&tecnico=` | Listar reportes (guías) |
| POST | `/api/guias` | Crear |
| GET/PUT/DELETE | `/api/guias/{id}` | Ver / crear-o-actualizar / eliminar |
| GET | `/api/inspecciones?inspector=&ticketId=` | Listar inspecciones (sin filtros: todas, para el administrador) |
| GET/PUT/DELETE | `/api/inspecciones/{id}` | Ver / crear-o-actualizar (sincronización) / anular un encargo no realizado |

**Por qué PUT `/{id}` para sincronizar:** el id (UUID) lo genera el teléfono cuando trabaja sin
conexión. Si la app reenvía el mismo registro (por ejemplo, se cortó la red justo después de
guardar), el servidor lo actualiza en vez de duplicarlo: la operación es idempotente.

## Códigos de respuesta

| Código | Cuándo |
|---|---|
| 200 / 201 / 204 | Correcto |
| 400 | Falla una validación: el JSON trae `errores` campo por campo |
| 401 | Credenciales inválidas |
| 403 | Cuenta pendiente de aprobación al iniciar sesión, o administrador sin permiso para aprobar cuentas |
| 404 | No existe el recurso |
| 409 | Lo impide una regla de negocio (cerrar sin reportes, solicitud ya procesada, correo o RUT repetido, cliente sin empresa, usuario sin pregunta de seguridad, inspección ya realizada o ticket ya inspeccionado) |

## Reglas de negocio principales

- Toda solicitud nace `POR_CONFIRMAR`. Una vez confirmada, rechazada o cancelada, ya no cambia.
- Al confirmar, en **una sola transacción**:
  - se registra el equipo (o se reutiliza por número de serie);
  - se crea el ticket con número correlativo asignado por el servidor, estado `ABIERTO` y el
    técnico elegido, que debe existir y estar activo;
  - la solicitud pasa a `CONFIRMADA`.
- Un usuario `CLIENTE` debe pertenecer a una empresa. Los demás roles no tienen empresa.
- No se elimina un usuario con tickets, solicitudes o inspecciones (se sugiere desactivarlo), ni una empresa
  con clientes.
- El reporte del técnico exige entre 1 y 15 fotos y latitud/longitud.
- Un ticket se cierra solo si tiene al menos un reporte.
- **Registro con aprobación:** `POST /api/auth/registro` crea la cuenta `PENDIENTE` (cualquier rol,
  con pregunta y respuesta de seguridad obligatorias). Una cuenta pendiente no inicia sesión (403)
  ni aparece en `/api/usuarios`. La aprueba o rechaza el administrador principal o un administrador
  con el permiso `puedeAprobar`. La respuesta y la clave se guardan con BCrypt.
- **Administrador principal (`admin@tactech.cl`):** se marca al arrancar (`DatosIniciales`). No se
  elimina, no se desactiva ni deja de ser administrador (409). Solo él otorga el permiso de aprobar
  cuentas a otros administradores (403 si lo intenta otro).
- **Contraseña temporal:** toda clave puesta por el administrador (al crear o editar) queda
  `claveTemporal = true`; el usuario la reemplaza en `/api/auth/perfil`. Recuperar con la pregunta
  de seguridad deja una clave propia (no temporal).
- **Imágenes de evidencias:** tabla `imagenes_evidencia` (`LONGBLOB`). La app sube cada foto, reducida
  a 1280 px, justo después de su reporte o inspección; así el administrador y el inspector la ven
  desde otro teléfono.
- **Foto de perfil:** tabla `fotos_usuario` (`LONGBLOB`, una por usuario), así se ve en cualquier
  dispositivo. El usuario solo guarda la fecha (`fotoActualizada`) para que la app refresque la imagen.
- Una inspección `REALIZADA` exige resultado y la ubicación del inspector, y no vuelve a
  `ASIGNADA` (409: gana el servidor). Solo se puede anular un encargo aún no realizado.
- **Distancia al técnico:** la calcula el servidor con la fórmula de Haversine entre la ubicación
  del inspector y la de la guía del técnico. No se usa el valor enviado por el teléfono.
- **Una sola inspección por ticket (409):** un ticket que ya tiene una inspección, asignada o
  realizada y de cualquier inspector, no admite otra (ni un nuevo encargo ni una inspección libre).
  Se puede inspeccionar en cualquier estado del ticket, aunque el técnico aún no emita reporte
  (entonces se guarda sin distancia).
- Al arrancar, `AjusteEsquema` deja la columna `usuarios.rol` como `VARCHAR(20)` para admitir el
  rol `INSPECTOR` en bases creadas con la versión anterior.

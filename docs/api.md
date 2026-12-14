# API REST de crossfit

Referencia de los endpoints de los dos microservicios. La documentación interactiva (OpenAPI 3) de cada servicio
está en `/swagger-ui.html`. Con Docker, el navegador solo habla con Nginx (`http://localhost:8080`), que enruta
`/api/**` al servicio correspondiente y publica la documentación en
<http://localhost:8080/swagger/user-service/swagger-ui.html> y
<http://localhost:8080/swagger/wod-service/swagger-ui.html>; en desarrollo local, en
<http://localhost:8081/swagger-ui.html> y <http://localhost:8082/swagger-ui.html>. En ambos casos "Try it out" llama
a `/api` en el mismo origen: obtén un token con `POST /api/auth/login` y pulsa **Authorize**.

## Convenciones

- Prefijo `/api`, cuerpos en JSON (`Content-Type: application/json`), fechas en ISO-8601 (`2026-03-21`).
- **Autenticación:** cabecera `Authorization: Bearer <accessToken>` con el token obtenido en `POST /api/auth/login`.
  Es un JWT HS256 con los claims `sub` (id del usuario), `email`, `name`, `role` (`USER`|`ADMIN`), `iat` y `exp`
  (8 h por defecto, `JWT_EXPIRATION_MINUTES`). Un cambio de rol se aplica al volver a iniciar sesión.
- **Acceso:** *público*, *autenticado* (cualquier rol), *ADMIN* o *propietario* (solo el usuario dueño del
  recurso).
- **Paginación:** parámetros `page` (desde 0), `size` (20 por defecto, máximo 100) y `sort=campo[,asc|desc]`
  (repetible). Respuesta:

  ```json
  {
    "content": [ ... ],
    "page": 0,
    "size": 20,
    "totalElements": 42,
    "totalPages": 3,
    "first": true,
    "last": false
  }
  ```

### Errores

Todos los errores siguen RFC 7807 (`Content-Type: application/problem+json`) con títulos y mensajes en español.
Los errores de validación incluyen la propiedad `errors` con un mensaje por campo:

```json
{
  "type": "about:blank",
  "title": "Datos no válidos",
  "status": 400,
  "detail": "La petición contiene campos no válidos",
  "instance": "/api/auth/register",
  "errors": {
    "email": "El email no tiene un formato válido",
    "password": "La contraseña debe tener entre 8 y 72 caracteres"
  }
}
```

Los errores que la interfaz tiene que distinguir llevan además la propiedad `code`: `EMAIL_NOT_VERIFIED` (login de
una cuenta sin confirmar) e `INVALID_VERIFICATION_LINK` (enlace de confirmación no válido).

| Estado | Cuándo |
|---|---|
| 400 | Validación de campos, JSON mal formado, tipo o valor de enumerado no válido (`errors.<campo>`), parámetro incorrecto |
| 401 | Falta el token, es inválido o ha caducado (incluye `WWW-Authenticate: Bearer`); credenciales incorrectas en el login |
| 403 | El rol no permite la operación o el recurso pertenece a otro usuario; login con el email sin confirmar (`code` `EMAIL_NOT_VERIFIED`) |
| 404 | El recurso no existe |
| 409 | Conflicto con el estado actual (email duplicado, último administrador, propuesta ya revisada…) |
| 429 | Demasiadas peticiones a `/api/auth/**` desde la misma IP; lo genera Nginx con `Retry-After: 60` (solo con la pila Docker) |
| 502 | Falló la llamada a otro microservicio y la operación no se ha completado |
| 500 | Error inesperado (el detalle técnico solo queda en el log) |

## user-service (puerto 8081)

### Autenticación — `/api/auth`

| Método | Ruta | Acceso | Descripción | Respuesta |
|---|---|---|---|---|
| POST | `/api/auth/register` | público | Alta de un atleta con rol `USER` (RF-01), pendiente de confirmar el email (D-50). Le envía de forma asíncrona el email de bienvenida con el enlace para confirmarlo; si el envío falla, el alta no se ve afectada y puede pedir otro | `201` `UserResponse` con `emailVerified: false` · `400` · `409` email ya registrado · `429` |
| POST | `/api/auth/login` | público | Inicio de sesión (RF-02, HU-01). Solo con el email confirmado | `200` `LoginResponse` · `400` · `401` · `403` `EMAIL_NOT_VERIFIED` si la contraseña es correcta pero el email no está confirmado · `429` |
| POST | `/api/auth/verify-email` | público | `{ token }` del enlace del email. Confirma el email y activa la cuenta. El enlace sirve una sola vez y caduca a las `VERIFICATION_EXPIRATION_HOURS` horas (24 por defecto) | `204` · `400` `INVALID_VERIFICATION_LINK` si no existe, ya se ha usado o ha caducado · `429` |
| POST | `/api/auth/resend-verification` | público | `{ email }`. Si es de una cuenta pendiente de confirmar, le envía un enlace nuevo que sustituye a los anteriores. Responde igual exista o no la cuenta, para no revelar qué emails están registrados | `202` · `400` · `429` |

El enlace del email es `APP_PUBLIC_URL/verify-email?token=…`: lo abre la SPA, que envía el código a
`/api/auth/verify-email` (un `GET` con efectos podría consumirlo un antivirus o una vista previa del correo). El
servicio guarda solo el SHA-256 del código. Las cuentas que crea un administrador, el administrador inicial y el
atleta de demostración no necesitan confirmación.

Con la pila Docker, Nginx limita `/api/auth/**` a 10 peticiones por minuto y por IP, con ráfagas de hasta 20, para
frenar ataques de fuerza bruta. Por encima responde `429` con un `ProblemDetail` (`title` "Demasiadas peticiones").

`RegisterRequest`

| Campo | Tipo | Reglas |
|---|---|---|
| `email` | string | obligatorio, formato `local@dominio.tld`, ≤ 255; se guarda en minúsculas |
| `password` | string | obligatorio, 8–72 caracteres |
| `name` | string | obligatorio, ≤ 120 |
| `weight` | number | opcional, kg, (0, 500] |
| `height` | number | opcional, cm, (0, 300] |

`LoginRequest`: `{ "email": "...", "password": "..." }` (ambos obligatorios).

`LoginResponse`

```json
{
  "accessToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "tokenType": "Bearer",
  "expiresIn": 28800,
  "user": { "id": 2, "email": "atleta@crossfit.local", "name": "Atleta Demo", "weight": 78.0, "height": 178.0, "role": "USER", "emailVerified": true }
}
```

`UserResponse`: `{ id, email, name, weight, height, role, emailVerified }` (nunca incluye la contraseña).

### Perfil — `/api/users/me`

| Método | Ruta | Acceso | Descripción | Respuesta |
|---|---|---|---|---|
| GET | `/api/users/me` | autenticado | Perfil propio | `200` `UserResponse` · `404` si la cuenta se ha eliminado |
| PUT | `/api/users/me` | autenticado | Edita `name`, `weight`, `height` (HU-07). El email no se modifica | `200` `UserResponse` · `400` |
| PUT | `/api/users/me/password` | autenticado | `{ currentPassword, newPassword }`. Verifica la actual; la nueva (8–72) debe ser distinta | `204` · `400` con `errors.currentPassword` o `errors.newPassword` |

### Administración de usuarios — `/api/admin/users` (ADMIN)

| Método | Ruta | Descripción | Respuesta |
|---|---|---|---|
| GET | `/api/admin/users?q=&page=&size=&sort=` | Listado paginado (HU-13). `q` busca en nombre o email sin distinguir mayúsculas. Orden por defecto `name`; solo se puede ordenar por `id`, `name`, `email`, `role` | `200` `PageResponse<UserResponse>` · `400` orden no permitido |
| GET | `/api/admin/users/{id}` | Detalle | `200` · `404` |
| POST | `/api/admin/users` | Crea un usuario con el rol elegido (RF-14). Mismos campos que el registro más `role` (`USER`\|`ADMIN`, obligatorio) | `201` + `Location` · `400` · `409` |
| PUT | `/api/admin/users/{id}` | Edita `name`, `weight`, `height`, `role` (obligatorio) | `200` · `400` · `404` · `409` |
| DELETE | `/api/admin/users/{id}` | Elimina el usuario y, en wod-service, sus resultados, resultados de benchmark, PRs y propuestas (RF-15) | `204` · `404` · `409` · `502` |

Reglas de negocio:

- Un administrador no puede eliminar su propia cuenta ni quitarse el rol `ADMIN` (`409`).
- No se puede eliminar ni degradar al último administrador (`409`).
- El borrado llama a `DELETE http://wod-service:8082/api/internal/users/{id}/data` reenviando el token del
  administrador. Si wod-service no responde o devuelve error, el usuario **no** se elimina y se devuelve `502`.

### Infraestructura

| Ruta | Acceso | Descripción |
|---|---|---|
| `/actuator/health` (`/liveness`, `/readiness`) | público | Estado del servicio (usado por el `HEALTHCHECK` de Docker) |
| `/actuator/info` | público | Nombre, descripción y versión |
| `/swagger-ui.html`, `/v3/api-docs` | público | Documentación OpenAPI con el esquema Bearer configurado |

## wod-service (puerto 8082)

### Formato del campo `result`

El texto del resultado sigue un formato canónico según el tipo del WOD o benchmark; el backend lo valida (`400` con
`errors.result` si no cumple) y lo guarda normalizado.

| Tipo | Formato | Ejemplos | Valor numérico para gráficas |
|---|---|---|---|
| `FOR_TIME` | `mm:ss` (minutos sin límite de 2 cifras) | `05:30`, `42:07`, `125:00` | segundos (menos es mejor) |
| `AMRAP` | `R+r` (rondas + repeticiones extra, r ≤ 999) | `12+5`, `8+0` | `R × 1000 + r` (más es mejor) |
| `EMOM` | `R` (rondas completadas) | `10` | rondas (más es mejor) |

Sufijo opcional con el peso utilizado: ` @ Nkg` (p. ej. `05:30 @ 43kg`, `12+5 @ 42.5kg`). Se aceptan variantes
(`5:30`, `12 + 5`, `@43KG`, `42,5 kg`) que se guardan en forma canónica. El resultado debe ser mayor que cero.

### WODs — `/api/wods`

| Método | Ruta | Acceso | Descripción | Respuesta |
|---|---|---|---|---|
| GET | `/api/wods?from=&to=&type=&page=&size=&sort=` | autenticado | Catálogo paginado (RF-03). `from`/`to` inclusivos (ISO-8601), `type` = `FOR_TIME`\|`AMRAP`\|`EMOM`. Orden por defecto `date,desc`; se puede ordenar por `id`, `date`, `name`, `type`. Un USER solo ve los WODs aprobados; un ADMIN, todos | `200` `PageResponse<WodResponse>` · `400` |
| GET | `/api/wods/today` | autenticado | WOD(s) aprobados con la fecha de hoy en `APP_TIMEZONE` (HU-02). Lista, puede estar vacía | `200` `WodResponse[]` |
| GET | `/api/wods/{id}` | autenticado | Detalle. Un USER recibe `404` si el WOD no está aprobado | `200` · `404` |
| POST | `/api/wods` | ADMIN | Crea un WOD (RF-10, HU-09) | `201` + `Location` · `400` · `403` |
| PUT | `/api/wods/{id}` | ADMIN | Modifica un WOD (RF-11, HU-10). No se puede cambiar el tipo si ya tiene resultados | `200` · `400` · `403` · `404` · `409` |
| DELETE | `/api/wods/{id}` | ADMIN | Elimina el WOD y sus resultados (RF-12, HU-11) | `204` · `403` · `404` |

`WodRequest`

| Campo | Tipo | Reglas |
|---|---|---|
| `name` | string | obligatorio, ≤ 120 |
| `description` | string | obligatorio, ≤ 5000; admite saltos de línea |
| `type` | enum | obligatorio: `FOR_TIME`, `AMRAP`, `EMOM` |
| `date` | date | obligatoria, `YYYY-MM-DD` |
| `approved` | boolean | opcional, `true` por defecto |

`WodResponse`

```json
{
  "id": 1,
  "name": "Fran",
  "description": "21-15-9\nThrusters (43/29 kg)\nPull-ups",
  "type": "FOR_TIME",
  "date": "2026-03-21",
  "approved": true,
  "myResult": { "id": 7, "result": "04:05 @ 40kg", "createdAt": "2026-03-21T10:15:00" }
}
```

`myResult` es el resultado del usuario autenticado en ese WOD, o `null` si aún no ha registrado ninguno.

### Resultados de WOD

| Método | Ruta | Acceso | Descripción | Respuesta |
|---|---|---|---|---|
| POST | `/api/wods/{id}/results` | autenticado | Registra el resultado propio (RF-04, HU-03) con el formato del tipo del WOD. Uno por WOD; no se admiten WODs de fecha futura | `201` `ResultResponse` · `400` · `404` · `409` ya registrado |
| GET | `/api/results/me?page=&size=&sort=` | autenticado | Histórico propio paginado (RF-05). Orden por defecto `createdAt,desc`; se puede ordenar por `id`, `createdAt`, `wod.date`, `wod.name` | `200` `PageResponse<ResultResponse>` |
| PUT | `/api/results/{id}` | propietario | Edita el resultado (mismo formato) | `200` · `400` · `403` · `404` |
| DELETE | `/api/results/{id}` | propietario | Borra el resultado | `204` · `403` · `404` |

`ResultRequest`: `{ "result": "04:05 @ 40kg" }` (obligatorio, ≤ 100).

`ResultResponse`

```json
{
  "id": 7,
  "wodId": 1,
  "wodName": "Fran",
  "wodType": "FOR_TIME",
  "wodDate": "2026-03-21",
  "result": "04:05 @ 40kg",
  "createdAt": "2026-03-21T10:15:00"
}
```

### Benchmarks

| Método | Ruta | Acceso | Descripción | Respuesta |
|---|---|---|---|---|
| GET | `/api/benchmarks` | autenticado | Todos los benchmarks ordenados por nombre, con mi mejor resultado (RF-06, HU-04). Se siembran Fran, Grace, Helen, Diane, Elizabeth, Isabel, Cindy, Annie, Karen y Murph | `200` `BenchmarkResponse[]` |
| GET | `/api/benchmarks/{id}` | autenticado | Detalle con mi mejor resultado | `200` · `404` |
| POST | `/api/benchmarks` | ADMIN | Crea un benchmark (RF-13, HU-12). `{ name, description, type }`, mismas reglas que un WOD; nombre único sin distinguir mayúsculas | `201` + `Location` · `400` · `403` · `409` |
| PUT | `/api/benchmarks/{id}` | ADMIN | Modifica un benchmark. No se puede cambiar el tipo si ya tiene resultados | `200` · `400` · `403` · `404` · `409` |
| DELETE | `/api/benchmarks/{id}` | ADMIN | Elimina el benchmark y sus resultados | `204` · `403` · `404` |
| POST | `/api/benchmarks/{id}/results` | autenticado | Registra un resultado propio (RF-07, HU-05) con el formato del tipo. Se puede repetir | `201` `BenchmarkResultResponse` · `400` · `404` |
| GET | `/api/benchmarks/{id}/results/me` | autenticado | Mis resultados en ese benchmark, del más antiguo al más reciente, con `score` para la gráfica (RF-09) | `200` `BenchmarkResultResponse[]` · `404` |
| DELETE | `/api/benchmark-results/{id}` | propietario | Borra un resultado propio | `204` · `403` · `404` |

`BenchmarkResponse`

```json
{
  "id": 1,
  "name": "Fran",
  "description": "21-15-9 repeticiones de:\n- Thrusters (43/29 kg)\n- Pull-ups\n\nPor tiempo.",
  "type": "FOR_TIME",
  "createdAt": "2026-03-01T09:00:00",
  "myBest": { "resultId": 12, "result": "04:50 @ 43kg", "score": 290, "createdAt": "2026-03-18T19:30:00" }
}
```

`myBest` es `null` si no hay resultados. La mejor marca es la de menor `score` en `FOR_TIME` y la de mayor en `AMRAP`
y `EMOM`; en caso de empate, la más antigua.

`BenchmarkResultResponse`: `{ id, benchmarkId, benchmarkName, benchmarkType, result, score, createdAt }`.

### Récords personales

| Método | Ruta | Acceso | Descripción | Respuesta |
|---|---|---|---|---|
| GET | `/api/exercises` | autenticado | Ejercicios disponibles (`ExerciseType`) | `200` `string[]` |
| GET | `/api/personal-records/me?exercise=` | autenticado | Mis marcas, de la más antigua a la más reciente, opcionalmente de un ejercicio (gráfica de evolución, RF-09) | `200` `PersonalRecordResponse[]` · `400` |
| GET | `/api/personal-records/me/best` | autenticado | Mi mejor marca (mayor peso) en cada ejercicio con registros (RF-08, HU-06) | `200` `PersonalRecordResponse[]` |
| POST | `/api/personal-records` | autenticado | Registra una marca `{ exercise, weight }` | `201` · `400` |
| PUT | `/api/personal-records/{id}` | propietario | Edita una marca | `200` · `400` · `403` · `404` |
| DELETE | `/api/personal-records/{id}` | propietario | Borra una marca | `204` · `403` · `404` |

Ejercicios: `BACK_SQUAT`, `FRONT_SQUAT`, `DEADLIFT`, `BENCH_PRESS`, `STRICT_PRESS`, `PUSH_PRESS`, `PUSH_JERK`,
`SPLIT_JERK`, `CLEAN`, `SNATCH`, `CLEAN_AND_JERK`, `OVERHEAD_SQUAT`. `weight` en kg, mayor que 0, como máximo 999,99
y con dos decimales a lo sumo.

`PersonalRecordResponse`: `{ "id": 3, "exercise": "BACK_SQUAT", "weight": 120.00, "createdAt": "2026-03-21T10:15:00" }`.

### Propuestas de WOD

| Método | Ruta | Acceso | Descripción | Respuesta |
|---|---|---|---|---|
| POST | `/api/proposals` | autenticado | Propone un WOD `{ name, description, type }` (HU-08). Queda `PENDING` | `201` `ProposalResponse` · `400` |
| GET | `/api/proposals/me` | autenticado | Mis propuestas, de la más reciente a la más antigua, con su estado | `200` `ProposalResponse[]` |
| GET | `/api/admin/proposals?status=&page=&size=&sort=` | ADMIN | Propuestas paginadas, opcionalmente por estado (`PENDING`\|`APPROVED`\|`REJECTED`). Orden por defecto `createdAt,desc`; se puede ordenar por `id`, `createdAt`, `name`, `status`, `type` | `200` `PageResponse<ProposalResponse>` · `403` |
| POST | `/api/admin/proposals/{id}/approve` | ADMIN | Cuerpo opcional `{ "date": "2026-03-21" }` (por defecto, hoy). Pasa a `APPROVED` y crea en la misma transacción un WOD aprobado con el nombre, la descripción y el tipo de la propuesta (HU-14) | `200` `ProposalApprovalResponse` · `403` · `404` · `409` si no está `PENDING` |
| POST | `/api/admin/proposals/{id}/reject` | ADMIN | Pasa a `REJECTED` (HU-15) | `200` `ProposalResponse` · `403` · `404` · `409` si no está `PENDING` |

`ProposalResponse`: `{ id, userId, name, description, type, status, createdAt }`. El frontend muestra el nombre del
autor cruzando `userId` con el listado de usuarios de user-service.

`ProposalApprovalResponse`: `{ "proposal": ProposalResponse, "wod": WodResponse }`.

### Estadísticas

| Método | Ruta | Acceso | Descripción | Respuesta |
|---|---|---|---|---|
| GET | `/api/stats/me` | autenticado | Totales, actividad de los últimos 30 días por semana y último resultado | `200` `StatsResponse` |

```json
{
  "totals": { "wodsCompleted": 11, "benchmarkResults": 9, "personalRecords": 15 },
  "weeklyActivity": [
    { "weekStart": "2026-02-16", "wods": 1, "benchmarks": 0, "personalRecords": 0 },
    { "weekStart": "2026-02-23", "wods": 3, "benchmarks": 2, "personalRecords": 4 }
  ],
  "lastResult": {
    "kind": "BENCHMARK", "referenceId": 7, "name": "Cindy", "type": "AMRAP",
    "result": "18+10", "createdAt": "2026-03-20T19:30:00"
  }
}
```

La ventana son los 30 días que terminan hoy, agrupados en semanas de lunes a domingo (`weekStart` es el lunes; la
primera semana puede empezar antes de la ventana). `lastResult` es el resultado de WOD (`kind: "WOD"`) o de
benchmark más reciente, o `null`.

### API interna

| Método | Ruta | Acceso | Descripción | Respuesta |
|---|---|---|---|---|
| DELETE | `/api/internal/users/{userId}/data` | ADMIN, solo red interna | Borra en una transacción los resultados de WOD, los resultados de benchmark, los récords y las propuestas del usuario. Lo llama user-service al eliminar un usuario (RF-15). Idempotente. Los WODs creados a partir de sus propuestas se conservan. Nginx devuelve `404` a esta ruta desde fuera | `204` · `401` · `403` |

### Infraestructura

Igual que en user-service: `/actuator/health`, `/actuator/info`, `/swagger-ui.html` y `/v3/api-docs` son públicos.

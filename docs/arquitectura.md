# Arquitectura de crossfit

## 1. Visión general

crossfit sigue una arquitectura de **microservicios** con una SPA como cliente. Cada servicio es dueño de sus datos
(una base de datos PostgreSQL por servicio) y se comunica con el resto solo por HTTP. Nginx es el único punto de
entrada: sirve la SPA y enruta la API, de modo que el navegador habla con un solo origen.

```mermaid
flowchart TB
    subgraph Cliente
        B[Navegador<br/>SPA Vue 3]
    end
    subgraph Red Docker wodtracker
        N[frontend · Nginx :8080<br/>SPA + reverse proxy]
        U[user-service :8081<br/>Spring Boot 3.5]
        W[wod-service :8082<br/>Spring Boot 3.5]
        PU[(postgres-users<br/>wodtracker_users)]
        PW[(postgres-wods<br/>wodtracker_wods)]
        M[mailpit<br/>SMTP :1025 · UI :8025]
        A[adminer :8090]
    end
    B -- HTTPS/HTTP --> N
    N -- "/api/auth/** · /api/users/** · /api/admin/users/**" --> U
    N -- "/api/** (resto)" --> W
    N -. "/api/internal/**" .-> X[404]
    U -- JPA/Flyway --> PU
    W -- JPA/Flyway --> PW
    U -- "SMTP (email de bienvenida y confirmación)" --> M
    U -- "DELETE /api/internal/users/{id}/data<br/>(JWT del administrador)" --> W
    A --> PU
    A --> PW
```

| Componente | Responsabilidad | Tecnología |
|---|---|---|
| **frontend** | SPA *mobile-first* e instalable (PWA); Nginx sirve los estáticos, hace de *reverse proxy*, bloquea `/api/internal/**` y publica Swagger UI | Vue 3, Vite, Pinia, Vue Router, Axios, Chart.js, Service Worker, Nginx |
| **user-service** | Registro, login y emisión de JWT, perfil, gestión de usuarios, administrador inicial, confirmación del email del registro | Spring Boot 3.5, Spring Security, OAuth2 Resource Server, JPA, Flyway, Spring Mail |
| **wod-service** | WODs, resultados, benchmarks, récords, propuestas, estadísticas y borrado de los datos de un usuario | Spring Boot 3.5, Spring Security, OAuth2 Resource Server, JPA, Flyway |
| **postgres-users / postgres-wods** | Persistencia independiente de cada servicio | PostgreSQL 16 |
| **mailpit** | Servidor SMTP de pruebas con interfaz web | Mailpit |
| **adminer** | Administración de las bases de datos | Adminer |
| **caddy** (opcional) | HTTPS delante de Nginx, con certificado de Let's Encrypt o de su propia CA (`docker-compose.https.yml`) | Caddy 2 |

**Aplicación instalable y sin conexión.** La SPA tiene manifiesto (`manifest.webmanifest`) e iconos, así que se
puede instalar en el móvil. El *build* genera un *service worker* (`/sw.js`) con un plugin de Vite propio, que no
necesita dependencias nuevas.

- Al instalarse, el *service worker* guarda toda la SPA: todas las vistas, también las que se cargan bajo demanda
  como el cronómetro.
- Las páginas se piden primero a la red. Si no hay conexión o la red tarda más de 4 s, se sirve la SPA de la caché.
- Los estáticos salen de la caché, porque su nombre lleva un *hash* del contenido.
- `/api` y `/swagger` van siempre a la red, así que los datos nunca salen de una caché.
- Cada *build* crea una caché nueva y borra la anterior.

Con esto, el cronómetro funciona sin cobertura mientras la sesión siga vigente. Además usa la Screen Wake Lock API
para que la pantalla no se apague durante el WOD, y la aplicación avisa cuando no hay conexión.

## 2. Arquitectura interna de los servicios

Los dos servicios siguen la misma arquitectura en capas `controller → service → repository`:

```mermaid
flowchart LR
    C["controller<br/>REST, validación @Valid,<br/>sin lógica"] --> S["service<br/>lógica de negocio,<br/>@Transactional,<br/>comprobaciones de propiedad"]
    S --> R[repository<br/>Spring Data JPA]
    R --> D[(PostgreSQL)]
    S --> MP[mapper<br/>entidad ↔ DTO]
    C -. DTO record .-> MP
    E["exception<br/>@RestControllerAdvice<br/>ProblemDetail"] -.-> C
    SEC[security<br/>SecurityFilterChain,<br/>JWT, roles] -.-> C
```

| Paquete | Contenido |
|---|---|
| `controller` | Endpoints REST. Reciben DTOs validados, obtienen el usuario del JWT y delegan en un servicio |
| `service` | Reglas de negocio, transacciones y comprobación de propiedad (403 si el recurso es de otro usuario) |
| `repository` | Interfaces de Spring Data JPA (consultas derivadas, `@Query`, `Specification`, bloqueos) |
| `domain` | Entidades JPA y enumerados (y `ResultFormat` en wod-service) |
| `dto` | `record` de petición y respuesta; las entidades nunca salen de la capa de servicio |
| `mapper` | Conversión explícita entre entidades y DTOs |
| `security` | Cadena de filtros, codificación/decodificación del JWT y conversión del claim `role` |
| `config` | Propiedades tipadas, reloj (`Clock` en `APP_TIMEZONE`), OpenAPI, inicializadores |
| `exception` | Excepciones de negocio y el manejador global que las traduce a `ProblemDetail` |

El frontend se organiza en `api` (un módulo por recurso sobre un cliente Axios común), `stores` (Pinia),
`router` (rutas y *guards*), `layouts`, `views`, `components`, `composables` y `utils`.

## 3. Modelo de datos

Cada base de datos la gestiona Flyway (`V1__init.sql` para el esquema y `V2__seed.sql` para los datos iniciales);
Hibernate solo valida (`ddl-auto=validate`).

### 3.1 user-service (`wodtracker_users`)

```mermaid
erDiagram
    USERS {
        BIGINT id PK
        VARCHAR_255 email UK "en minúsculas"
        VARCHAR_255 password "hash BCrypt"
        VARCHAR_120 name
        DOUBLE weight "kg, opcional"
        DOUBLE height "cm, opcional"
        VARCHAR_20 role "USER | ADMIN"
    }
```

### 3.2 wod-service (`wodtracker_wods`)

```mermaid
erDiagram
    WODS ||--o{ RESULTS : "tiene (ON DELETE CASCADE)"
    BENCHMARKS ||--o{ BENCHMARK_RESULTS : "tiene (ON DELETE CASCADE)"

    WODS {
        BIGINT id PK
        VARCHAR_120 name
        TEXT description
        VARCHAR_20 type "FOR_TIME | AMRAP | EMOM"
        DATE date "índice"
        BOOLEAN approved "true por defecto"
    }
    RESULTS {
        BIGINT id PK
        BIGINT user_id "índice; usuario de user-service"
        BIGINT wod_id FK "índice"
        VARCHAR_100 result "formato canónico"
        TIMESTAMP created_at
    }
    BENCHMARKS {
        BIGINT id PK
        VARCHAR_120 name UK
        TEXT description
        VARCHAR_20 type "FOR_TIME | AMRAP | EMOM"
        TIMESTAMP created_at
    }
    BENCHMARK_RESULTS {
        BIGINT id PK
        BIGINT benchmark_id FK
        BIGINT user_id "índice (user_id, benchmark_id)"
        VARCHAR_100 result
        TIMESTAMP created_at
    }
    PERSONAL_RECORDS {
        BIGINT id PK
        BIGINT user_id "índice (user_id, exercise)"
        VARCHAR_40 exercise "ExerciseType"
        NUMERIC_6_2 weight "kg > 0"
        TIMESTAMP created_at
    }
    WOD_PROPOSALS {
        BIGINT id PK
        BIGINT user_id
        VARCHAR_120 name
        TEXT description
        VARCHAR_20 type "WodType"
        VARCHAR_20 status "PENDING | APPROVED | REJECTED; índice"
        TIMESTAMP created_at
    }
```

`user_id` no tiene clave foránea porque el usuario vive en otra base de datos. La integridad se mantiene por
aplicación: al eliminar un usuario, user-service pide a wod-service que borre sus datos (sección 5.2). `results`
tiene además una restricción única `(user_id, wod_id)`: un resultado por atleta y WOD.

### 3.3 Enumerados

```mermaid
classDiagram
    class Role {
        <<enumeration>>
        USER
        ADMIN
    }
    class WodType {
        <<enumeration>>
        FOR_TIME
        AMRAP
        EMOM
        +scoreKind() ScoreKind
    }
    class BenchmarkType {
        <<enumeration>>
        FOR_TIME
        AMRAP
        EMOM
        +scoreKind() ScoreKind
    }
    class ScoreKind {
        <<enumeration>>
        TIME
        ROUNDS_AND_REPS
        ROUNDS
        +lowerIsBetter() boolean
        +isBetter(long, long) boolean
    }
    class ProposalStatus {
        <<enumeration>>
        PENDING
        APPROVED
        REJECTED
    }
    class ExerciseType {
        <<enumeration>>
        BACK_SQUAT
        FRONT_SQUAT
        DEADLIFT
        BENCH_PRESS
        STRICT_PRESS
        PUSH_PRESS
        PUSH_JERK
        SPLIT_JERK
        CLEAN
        SNATCH
        CLEAN_AND_JERK
        OVERHEAD_SQUAT
    }
    WodType --> ScoreKind
    BenchmarkType --> ScoreKind
```

## 4. Diagramas de clases

### 4.1 user-service

```mermaid
classDiagram
    direction LR
    class AuthController {
        +register(RegisterRequest) UserResponse
        +login(LoginRequest) LoginResponse
    }
    class ProfileController {
        +getProfile(Jwt)
        +updateProfile(Jwt, UpdateProfileRequest)
        +changePassword(Jwt, ChangePasswordRequest)
    }
    class UserAdminController {
        +list(q, Pageable)
        +get(id)
        +create(CreateUserRequest)
        +update(id, UpdateUserRequest, Jwt)
        +delete(id, Jwt)
    }
    class AuthService {
        +register(RegisterRequest) UserResponse
        +login(LoginRequest) LoginResponse
    }
    class ProfileService {
        +getProfile(userId)
        +updateProfile(userId, req)
        +changePassword(userId, req)
    }
    class UserAdminService {
        +list(query, Pageable) PageResponse
        +get(id)
        +create(req)
        +update(id, req, adminId)
        +delete(id, adminId, token)
    }
    class WelcomeMailService {
        +onUserRegistered(UserRegisteredEvent)
    }
    class WodServiceClient {
        +deleteUserData(userId, bearerToken)
    }
    class JwtTokenService {
        +issue(User) IssuedToken
    }
    class UserRepository {
        <<interface>>
        +findByEmail(email)
        +existsByEmail(email)
        +countByRole(role)
        +search(query, Pageable)
    }
    class User {
        -Long id
        -String email
        -String password
        -String name
        -Double weight
        -Double height
        -Role role
    }
    class UserMapper
    class AdminInitializer {
        <<ApplicationRunner>>
    }
    class DemoUserInitializer {
        <<ApplicationRunner, perfil demo>>
    }

    AuthController --> AuthService
    ProfileController --> ProfileService
    UserAdminController --> UserAdminService
    AuthService --> UserRepository
    AuthService --> JwtTokenService
    AuthService ..> WelcomeMailService : UserRegisteredEvent (tras commit, @Async)
    ProfileService --> UserRepository
    UserAdminService --> UserRepository
    UserAdminService --> WodServiceClient
    AuthService --> UserMapper
    UserAdminService --> UserMapper
    UserRepository --> User
    AdminInitializer --> UserRepository
    DemoUserInitializer --> UserRepository
```

### 4.2 wod-service

```mermaid
classDiagram
    direction LR
    class Wod {
        -Long id
        -String name
        -String description
        -WodType type
        -LocalDate date
        -boolean approved
    }
    class WodResult {
        -Long id
        -Long userId
        -String result
        -LocalDateTime createdAt
    }
    class Benchmark {
        -Long id
        -String name
        -String description
        -BenchmarkType type
        -LocalDateTime createdAt
    }
    class BenchmarkResult {
        -Long id
        -Long userId
        -String result
        -LocalDateTime createdAt
    }
    class PersonalRecord {
        -Long id
        -Long userId
        -ExerciseType exercise
        -BigDecimal weight
        -LocalDateTime createdAt
    }
    class WodProposal {
        -Long id
        -Long userId
        -String name
        -String description
        -WodType type
        -ProposalStatus status
        -LocalDateTime createdAt
    }
    class ResultFormat {
        <<utility>>
        +parse(ScoreKind, String) ParsedResult
    }

    WodResult "*" --> "1" Wod
    BenchmarkResult "*" --> "1" Benchmark

    class WodService {

        +list(filter, Pageable, user)

        +today(user)

        +get(id, user)

        +create(req)

        +update(id, req, user)

        +delete(id)

        +findVisible(id, user)

    }
    class ResultService {
        +register(wodId, req, user)
        +history(userId, Pageable)
        +update(id, req, user)
        +delete(id, user)
    }
    class BenchmarkService {
        +list(userId)
        +get(id, userId)
        +create(req)
        +update(id, req, userId)
        +delete(id)
    }
    class BenchmarkResultService {
        +register(benchmarkId, req, userId)
        +history(benchmarkId, userId)
        +delete(id, user)
    }
    class PersonalRecordService {
        +list(userId, exercise)
        +best(userId)
        +create(req, userId)
        +update(id, req, user)
        +delete(id, user)
    }
    class ProposalService {
        +create(req, userId)
        +mine(userId)
        +list(status, Pageable)
        +approve(id, req)
        +reject(id)
    }
    class StatsService {
        +forUser(userId) StatsResponse
    }
    class UserDataService {
        +deleteAllFor(userId)
    }

    ResultService --> WodService
    ResultService ..> ResultFormat
    BenchmarkResultService --> BenchmarkService
    BenchmarkResultService ..> ResultFormat
    ProposalService ..> Wod : crea al aprobar
    WodService ..> Wod
    ResultService ..> WodResult
    BenchmarkService ..> Benchmark
    PersonalRecordService ..> PersonalRecord
    ProposalService ..> WodProposal
    StatsService ..> WodResult
    StatsService ..> BenchmarkResult
    StatsService ..> PersonalRecord
    UserDataService ..> WodResult
    UserDataService ..> BenchmarkResult
    UserDataService ..> PersonalRecord
    UserDataService ..> WodProposal
```

Cada servicio usa su repositorio Spring Data (`WodRepository` con `Specification`, `WodResultRepository`,
`BenchmarkRepository`, `BenchmarkResultRepository`, `PersonalRecordRepository`, `WodProposalRepository` con
bloqueo pesimista para revisar propuestas) y un mapeador explícito a DTO.

## 5. Flujos entre servicios

### 5.1 Inicio de sesión y llamadas autenticadas

```mermaid
sequenceDiagram
    actor A as Atleta
    participant SPA
    participant N as Nginx
    participant U as user-service
    participant W as wod-service
    A->>SPA: email y contraseña
    SPA->>N: POST /api/auth/login
    N->>U: POST /api/auth/login
    U->>U: BCrypt.matches · firma JWT HS256 (sub, email, name, role, iat, exp)
    U-->>SPA: 200 {accessToken, tokenType, expiresIn, user}
    SPA->>SPA: guarda la sesión en localStorage y programa la caducidad
    SPA->>N: GET /api/wods/today (Authorization: Bearer …)
    N->>W: GET /api/wods/today
    W->>W: valida firma y exp con JWT_SECRET · role → ROLE_USER
    W-->>SPA: 200 [WodResponse con myResult]
```

### 5.2 Eliminación de un usuario (RF-15)

```mermaid
sequenceDiagram
    actor Ad as Administrador
    participant N as Nginx
    participant U as user-service
    participant PU as postgres-users
    participant W as wod-service
    participant PW as postgres-wods
    Ad->>N: DELETE /api/admin/users/{id}
    N->>U: DELETE /api/admin/users/{id}
    U->>U: no es él mismo · no deja el sistema sin administradores
    U->>PU: BEGIN · DELETE users WHERE id · flush
    U->>W: DELETE /api/internal/users/{id}/data (JWT del administrador)
    W->>PW: BEGIN · borra results, benchmark_results, personal_records, wod_proposals · COMMIT
    alt wod-service responde 204
        W-->>U: 204
        U->>PU: COMMIT
        U-->>Ad: 204
    else error, red o timeout
        W--xU: fallo
        U->>PU: ROLLBACK
        U-->>Ad: 502 ProblemDetail ("el usuario no se ha eliminado")
    end
```

### 5.3 Aprobación de una propuesta

```mermaid
sequenceDiagram
    actor Ad as Administrador
    participant W as wod-service
    participant PW as postgres-wods
    Ad->>W: POST /api/admin/proposals/{id}/approve {date}
    W->>PW: BEGIN · SELECT … FOR UPDATE (wod_proposals)
    alt status = PENDING
        W->>PW: INSERT wods (nombre, descripción y tipo de la propuesta, approved = true)
        W->>PW: UPDATE wod_proposals SET status = APPROVED · COMMIT
        W-->>Ad: 200 {proposal, wod}
    else ya revisada
        W->>PW: ROLLBACK
        W-->>Ad: 409 ProblemDetail
    end
```

## 6. Seguridad

- **Autenticación:** user-service emite un JWT HS256 firmado con `JWT_SECRET` (≥ 32 bytes) que caduca a las 8 h
  (`JWT_EXPIRATION_MINUTES`). Ambos servicios son *resource servers* y validan firma y caducidad con el mismo
  secreto (`NimbusJwtDecoder.withSecretKey`). Sesión *stateless* y CSRF desactivado.
- **Autorización:** el claim `role` se convierte en la autoridad `ROLE_USER` o `ROLE_ADMIN`. Las rutas de
  administración (`/api/admin/**`, escritura de `/api/wods` y `/api/benchmarks`, `/api/internal/**`) exigen
  `ADMIN` en la `SecurityFilterChain` y, además, con `@PreAuthorize` en los controladores. La propiedad de
  resultados, récords y propuestas se comprueba en los servicios (`403` si el recurso es de otro usuario).
- **Contraseñas:** BCrypt; nunca se devuelven ni se registran en logs. El login responde igual a un email
  inexistente que a una contraseña incorrecta.
- **Errores:** todos como `ProblemDetail` (RFC 7807) en español, también los `401`/`403` de la cadena de filtros, sin
  trazas internas.
- **Perímetro:** solo Nginx publica puerto para la aplicación y `/api/internal/**` responde `404` desde fuera.
  Nginx limita `/api/auth/**` a 10 peticiones por minuto y por IP, con ráfagas de 20, y responde `429` como
  `ProblemDetail`. También añade cabeceras de seguridad:
  - `Content-Security-Policy` estricta: solo recursos del propio origen y sin *scripts* ni estilos en línea; Swagger UI
    admite estilos en línea;
  - `Strict-Transport-Security`, solo si la petición llega por HTTPS;
  - `X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy` y `Permissions-Policy`.

  CORS solo admite el servidor de desarrollo (`http://localhost:5173`).
- **Secretos:** solo por variables de entorno (`.env`, fuera del control de versiones); Compose falla si faltan.

## 7. Despliegue e integración continua

```mermaid
flowchart LR
    Dev[Push / PR] --> CI[ci.yml<br/>verify + JaCoCo · lint + test + build<br/>SonarQube opcional]
    CI --> E2E[ci.yml · e2e<br/>docker compose up --build --wait<br/>smoke-test.sh · Mailpit · Swagger UI<br/>CSP en Chrome · PWA sin conexión · HTTPS · Playwright · 429]
    Main[Push a main / tag v*] --> DP[docker-publish.yml]
    DP --> CI2[ci.yml<br/>workflow reutilizable, e2e incluido]
    CI2 -->|verde| Build[Build & push<br/>user-service · wod-service · frontend]
    Build --> GHCR[(ghcr.io/&lt;owner&gt;/wodtracker-*<br/>latest · sha · versión)]
    GHCR --> Compose[docker compose up]
```

Las imágenes son *multi-stage*: Maven + JDK 17 → JRE 17 con usuario no root y `HEALTHCHECK` contra
`/actuator/health`, y Node 22 → Nginx para el frontend. `docker-compose.yml` arranca los 7 contenedores en orden
(`depends_on` con `service_healthy`) y `docker-compose.dev.yml` construye las imágenes desde el código.

Dependabot (`.github/dependabot.yml`) abre cada lunes *pull requests* con las actualizaciones de Maven, npm y
GitHub Actions. Las versiones menores y los parches van agrupados en una *pull request* por ecosistema, y cada una
pasa por `ci.yml`, `e2e` incluido.

# crossfit

Plataforma web para gestionar y seguir entrenamientos de CrossFit. Los atletas consultan el **WOD del día**,
registran sus **resultados** y los de los **benchmarks** (Fran, Murph, Grace…), llevan sus **récords personales**
con **gráficas de evolución**, **proponen WODs** y usan un **cronómetro** For Time / AMRAP / EMOM que funciona **sin
conexión** y mantiene la pantalla encendida; la aplicación se puede **instalar** en el móvil (PWA). Cada marca que
mejora la anterior se celebra con un aviso de **«¡Nuevo PR!»**, y una **calculadora de porcentajes** da las cargas de
entrenamiento a partir del 1RM. Los administradores gestionan usuarios, WODs, benchmarks y propuestas.

## Demostración

![Recorrido guiado por crossfit con subtítulos: registro y confirmación del email, WOD del día y resultados, benchmarks, récords y estadísticas, propuestas, cronómetro, administración del box, la API en Swagger UI y el cronómetro sin conexión en el móvil](demo.webp)

Recorrido completo, de unos 8 minutos y con subtítulos: registro con confirmación del email, WOD del día y su
resultado, benchmarks y récords con su evolución, el aviso de «¡Nuevo PR!» y la calculadora de porcentajes,
estadísticas, propuestas, cronómetro, perfil, la administración del box (usuarios, WODs, benchmarks y propuestas), la
API en Swagger UI y el móvil, donde el cronómetro funciona sin conexión.

## Arquitectura

```mermaid
flowchart LR
    B[Navegador] -->|:8080| N[frontend<br/>Nginx + SPA Vue 3]
    N -->|/api/auth, /api/users, /api/admin/users| U[user-service<br/>Spring Boot :8081]
    N -->|resto de /api| W[wod-service<br/>Spring Boot :8082]
    U --> PU[(PostgreSQL<br/>wodtracker_users)]
    W --> PW[(PostgreSQL<br/>wodtracker_wods)]
    U -->|SMTP| M[Mailpit :8025]
    U -->|DELETE /api/internal/...| W
```

| Módulo | Tecnología | Responsabilidad |
|---|---|---|
| `user-service/` | Java 17, Spring Boot 3.5, Spring Security (JWT HS256), JPA, Flyway | Registro con confirmación del email, login, perfil, gestión de usuarios |
| `wod-service/` | Java 17, Spring Boot 3.5, Spring Security (resource server), JPA, Flyway | WODs, resultados, benchmarks, PRs, propuestas, estadísticas |
| `frontend/` | Vue 3, Vite, Pinia, Vue Router, Axios, Chart.js, Nginx | SPA *mobile-first* y *reverse proxy* de la API |

Cada microservicio tiene su propia base de datos PostgreSQL 16. Más detalle en
[`docs/arquitectura.md`](docs/arquitectura.md).

## Requisitos previos

- Docker 24+ con Docker Compose v2.
- Para desarrollar sin Docker: JDK 17 o posterior, Node.js 22.12+ y PostgreSQL 16.

## Arranque en 3 comandos

```bash
cp .env.example .env
docker compose -f docker-compose.yml -f docker-compose.dev.yml up --build -d
scripts/smoke-test.sh   # opcional: prueba de extremo a extremo (necesita curl y jq)
```

El primer arranque compila las tres imágenes y puede tardar varios minutos. Con las imágenes ya publicadas en GHCR
basta `docker compose up -d` (define `GHCR_OWNER` en `.env`).

Para usar la aplicación en el móvil (instalarla, el cronómetro sin conexión y la pantalla siempre encendida) hace
falta HTTPS. Para ello se añade `-f docker-compose.https.yml`, que pone Caddy delante con un certificado de Let's
Encrypt o de su propia CA para la red del box. Los detalles están en
[`docs/instalacion.md`](docs/instalacion.md#https-con-caddy-opcional).

### URLs

| Servicio | URL |
|---|---|
| Aplicación | <http://localhost:8080> |
| Mailpit (correos enviados) | <http://localhost:8025> |
| Adminer (bases de datos) | <http://localhost:8090> — servidor `postgres-users` o `postgres-wods`, usuario y contraseña de `.env` |
| Swagger UI de user-service | <http://localhost:8080/swagger/user-service/swagger-ui.html> |
| Swagger UI de wod-service | <http://localhost:8080/swagger/wod-service/swagger-ui.html> |

### Credenciales de ejemplo (valores de `.env.example`, solo para desarrollo)

| Rol | Email | Contraseña |
|---|---|---|
| Administrador | `admin@crossfit.local` | `Admin1234!` |
| Atleta demo (perfil `demo`) | `atleta@crossfit.local` | `Atleta1234!` |

Con `SPRING_PROFILES_ACTIVE=demo` (valor por defecto en `.env.example`) se cargan un WOD para hoy, cuatro semanas
de WODs con resultados, benchmarks, récords y propuestas del atleta demo, para ver las gráficas y las estadísticas.

## Tests y calidad

```bash
cd user-service && ./mvnw verify      # tests + JaCoCo (cobertura de líneas >= 70 %)
cd wod-service  && ./mvnw verify
cd frontend && npm ci && npm run lint && npm run test -- --coverage && npm run build
cd frontend && BASE_URL=http://localhost:8080 npm run test:e2e   # Playwright en Chrome, con la pila levantada
```

| Módulo | Tests | Cobertura de líneas |
|---|---|---|
| user-service | 124 (unitarios, `@WebMvcTest` con seguridad, `@DataJpaTest`, integración `@SpringBootTest`) | 93,1 % |
| wod-service | 210 (ídem, más `ResultFormat` y el perfil `demo`) | 89,4 % |
| frontend | 304 (Vitest: utilidades, stores, router, composables, componentes, vistas y *service worker*) | 89,9 % |

GitHub Actions ejecuta todo lo anterior en cada *push* y *pull request* (`.github/workflows/ci.yml`). Después
levanta la pila completa con `docker compose` y ejecuta `scripts/smoke-test.sh` contra Nginx, que confirma el email
del atleta con el enlace que recibe en Mailpit. Además comprueba Swagger UI y Adminer. También comprueba el
endurecimiento de Nginx: las cabeceras CSP y HSTS, que la SPA y Swagger UI se renderizan en Chrome sin violaciones
de la CSP y que el login responde `429` si se supera el límite de peticiones. Por último, comprueba la PWA en Chrome:
con el frontend parado, el cronómetro se abre desde la caché del *service worker* y funciona. También comprueba el
HTTPS con Caddy. Además, los tests de Playwright recorren en Chrome el día de un atleta y la gestión del
administrador. Analiza con SonarQube si
hay secretos `SONAR_TOKEN` y `SONAR_HOST_URL`. Al integrar en `main` o etiquetar `v*` publica las imágenes en GHCR
(`.github/workflows/docker-publish.yml`). Dependabot propone cada semana las actualizaciones de Maven, npm y
GitHub Actions (`.github/dependabot.yml`), y cada propuesta pasa por el mismo CI. Para un SonarQube local:
`docker compose -f docker-compose.sonar.yml up -d`.

## Documentación

| Documento | Contenido |
|---|---|
| [`docs/instalacion.md`](docs/instalacion.md) | Manual de instalación y ejecución (Docker y desarrollo local) |
| [`docs/api.md`](docs/api.md) | Endpoints REST, formatos y errores |
| [`docs/arquitectura.md`](docs/arquitectura.md) | Arquitectura, modelo de datos, clases y seguridad |
| [`docs/historias-usuario.md`](docs/historias-usuario.md) | Historias de usuario y trazabilidad de requisitos |
| [`docs/decisiones.md`](docs/decisiones.md) | Decisiones tomadas ante ambigüedades de la especificación |
| [`docs/lineas-futuras.md`](docs/lineas-futuras.md) | Líneas futuras: migración a Spring Boot 4, RS256 y JWKS, *refresh tokens*, *outbox* y ranking |

## Estructura del repositorio

```
user-service/            Microservicio de usuarios (Maven, Dockerfile)
wod-service/             Microservicio de entrenamientos (Maven, Dockerfile)
frontend/                SPA Vue 3 (Vite) y configuración de Nginx
docker-compose.yml       Pila completa con las imágenes de GHCR
docker-compose.dev.yml   Override que construye las imágenes localmente
docker-compose.sonar.yml SonarQube Community local (opcional)
docker-compose.https.yml HTTPS con Caddy delante de Nginx (opcional; configuración en caddy/)
scripts/                 smoke-test.sh (extremo a extremo con curl + jq) y pwa-offline-check.mjs (PWA sin conexión)
.github/                 CI, publicación de imágenes y Dependabot
docs/                    Documentación
demo.webp                Recorrido guiado por la aplicación (animación con subtítulos)
```

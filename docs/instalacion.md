# Manual de instalación y ejecución

## 1. Con Docker (recomendado)

### Requisitos

- Docker Engine 24+ (o Docker Desktop) con Docker Compose v2 (`docker compose version`).
- Puertos libres en el host: 8080 (aplicación), 8090 (Adminer), 8025 y 1025 (Mailpit). Se pueden cambiar en
  `.env` (`FRONTEND_PORT`, `ADMINER_PORT`, `MAILPIT_UI_PORT`, `MAILPIT_SMTP_PORT`).
- Unos 3 GB libres de disco para las imágenes.

### Configuración

```bash
cp .env.example .env
```

`.env.example` contiene valores válidos **solo para desarrollo**. Antes de cualquier otro despliegue cambia al menos
los marcados con `[CAMBIAR]`:

| Variable | Uso |
|---|---|
| `JWT_SECRET` | Secreto HS256 compartido por los dos servicios; al menos 32 bytes (`openssl rand -base64 48`). Sin él, los servicios no arrancan |
| `JWT_EXPIRATION_MINUTES` | Validez del token (480 = 8 h) |
| `USERS_DB_*`, `WODS_DB_*` | Nombre, usuario y contraseña de cada base de datos |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `ADMIN_NAME` | Administrador inicial, que se crea al arrancar si no existe ninguno |
| `SPRING_PROFILES_ACTIVE` | `demo` carga datos de ejemplo; vacío, solo los benchmarks |
| `DEMO_USER_*` | Atleta del perfil `demo` (`DEMO_USER_ID` debe coincidir con el id que recibe, 2 en una instalación limpia) |
| `APP_TIMEZONE` | Zona horaria del box para el "WOD de hoy" y las fechas (por defecto `Europe/Madrid`) |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_FROM` | Servidor SMTP (Mailpit en local) y remitente |
| `APP_PUBLIC_URL` | Dirección pública de la aplicación, base del enlace para confirmar el email. Por defecto `http://localhost:FRONTEND_PORT`, o `https://SITE_ADDRESS:HTTPS_PORT` con HTTPS |
| `VERIFICATION_EXPIRATION_HOURS` | Horas de validez del enlace para confirmar el email (24) |
| `GHCR_OWNER`, `TAG` | Propietario y etiqueta de las imágenes en GitHub Container Registry |

Docker Compose se niega a arrancar si falta alguno de los secretos obligatorios, con un mensaje que indica cuál.

### Arranque

Construyendo las imágenes desde el código:

```bash
docker compose -f docker-compose.yml -f docker-compose.dev.yml up --build -d
```

O con las imágenes publicadas en GHCR (requiere `GHCR_OWNER` y, si el paquete es privado,
`docker login ghcr.io`):

```bash
docker compose up -d
```

Comprueba que los 7 contenedores están `healthy` (los servicios Java tardan hasta un minuto la primera vez):

```bash
docker compose ps
```

| Contenedor | Descripción |
|---|---|
| `postgres-users`, `postgres-wods` | PostgreSQL 16 con volúmenes persistentes |
| `user-service`, `wod-service` | Microservicios (solo accesibles dentro de la red `wodtracker`) |
| `frontend` | Nginx: SPA en <http://localhost:8080>, *proxy* de `/api` y Swagger UI de los servicios en <http://localhost:8080/swagger/user-service/swagger-ui.html> y <http://localhost:8080/swagger/wod-service/swagger-ui.html> |
| `adminer` | <http://localhost:8090> |
| `mailpit` | <http://localhost:8025> (aquí llegan los emails de bienvenida, con el enlace para confirmar la cuenta) |

### Prueba de extremo a extremo

Con la pila levantada, y `curl` y `jq` instalados:

```bash
scripts/smoke-test.sh                       # contra http://localhost:8080
BASE_URL=http://otro-host:8080 scripts/smoke-test.sh
MAILPIT_URL=http://localhost:8025 scripts/smoke-test.sh   # confirma el email con el enlace de Mailpit
```

Recorre: login del administrador → creación del WOD de hoy → registro de un atleta → login rechazado hasta confirmar
el email → confirmación con el enlace → login del atleta → WOD del día →
resultado → récord → propuesta → aprobación → comprobación del WOD creado → borrado del usuario → comprobación de
que sus datos han desaparecido. Termina con `Smoke test superado` y elimina lo que ha creado. Con `MAILPIT_URL`
lee por la API de Mailpit el email de bienvenida, confirma la cuenta con su enlace y comprueba que el enlace no se
puede volver a usar; el email se queda en Mailpit. Sin `MAILPIT_URL` no puede confirmar el email, así que la cuenta
del atleta la crea el administrador, que no necesita confirmación.

El job `e2e` de GitHub Actions hace lo mismo en cada *push*. Construye las imágenes, levanta la pila con
`docker compose up --build --wait` y ejecuta el smoke test con `MAILPIT_URL`. Después comprueba:

- Swagger UI y Adminer;
- las cabeceras de seguridad, y que la SPA y Swagger UI se renderizan en Chrome sin violaciones de la CSP;
- la PWA sin conexión (ver abajo);
- el HTTPS con Caddy;
- los flujos de la interfaz con Playwright (ver abajo);
- el límite de intentos de login.

Los tests de Playwright (`frontend/e2e/`) recorren la SPA en Chrome contra la pila levantada:

- **El día de un atleta:** registro y confirmación del email con el enlace que llega a Mailpit, resultado del WOD de
  hoy, historial, récords con el aviso «¡Nuevo PR!» y la calculadora, un benchmark y una propuesta.
- **El administrador:** aprueba una propuesta, crea un WOD y da de baja a un atleta con todos sus datos.

Crean sus datos con un sufijo único y los borran al terminar. Usan el Chrome instalado, sin descargar navegadores, y
leen el email de confirmación en Mailpit (`MAILPIT_URL`, por defecto <http://localhost:8025>):

```bash
cd frontend
BASE_URL=http://localhost:8080 npm run test:e2e   # contra Nginx (Docker)
BASE_URL=http://localhost:5173 npm run test:e2e   # contra el servidor de Vite con los dos servicios
```

### Aplicación instalable y sin conexión (PWA)

En el móvil, abre la aplicación en Chrome y usa «Instalar aplicación»; en Safari (iOS), «Compartir» y luego «Añadir a
pantalla de inicio». La primera visita con conexión guarda toda la SPA en la caché del *service worker*. Desde
entonces, el cronómetro se abre y funciona sin cobertura mientras la sesión siga vigente (el token dura
`JWT_EXPIRATION_MINUTES`). Durante el WOD la pantalla se mantiene encendida si el navegador admite la Screen Wake
Lock API.

El *service worker* y el bloqueo de pantalla solo funcionan en un contexto seguro: `localhost` o HTTPS. Desde
otro dispositivo de la red (`http://192.168.x.x:8080`) la aplicación funciona con conexión, pero no se instala ni
funciona sin ella. Para eso hace falta HTTPS, que el *overlay* de Caddy de la sección siguiente añade.

Para comprobarlo en local, con Chrome y Node 22 o superior y la pila levantada:

```bash
node scripts/pwa-offline-check.mjs online    # login, cronómetro y caché del service worker
docker compose stop frontend
node scripts/pwa-offline-check.mjs offline   # el cronómetro se abre desde la caché y funciona
docker compose start frontend
```

Si Chrome no está en el `PATH`, indica su ruta con `CHROME_BIN`.

### HTTPS con Caddy (opcional)

`docker-compose.https.yml` pone Caddy delante de Nginx. Caddy sirve la aplicación por HTTPS y redirige a ella las
peticiones por HTTP. Se configura en `.env`:

| Variable | Valor |
|---|---|
| `SITE_ADDRESS` | Dominio público, o nombre o IP del ordenador en la red local (`192.168.1.50`), sin puerto |
| `CADDY_TLS` | `internal` (CA propia de Caddy) o, con un dominio público, el email de la cuenta de Let's Encrypt |
| `HTTP_PORT`, `HTTPS_PORT` | Puertos publicados (80 y 443 por defecto) |

```bash
docker compose -f docker-compose.yml -f docker-compose.dev.yml -f docker-compose.https.yml up --build -d
```

Hay dos formas de usarlo:

- **Dominio público** (por ejemplo, `SITE_ADDRESS=wod.mibox.es` y `CADDY_TLS=admin@mibox.es`). El dominio debe
  apuntar al servidor y los puertos 80 y 443 deben ser accesibles desde Internet. Caddy obtiene y renueva solo el
  certificado de Let's Encrypt.
- **Red local del box** (`SITE_ADDRESS` con la IP del ordenador y `CADDY_TLS=internal`). Caddy firma el certificado
  con su propia CA, así que cada móvil debe confiar en ella. Sin eso, el navegador muestra un aviso y no instala la
  aplicación ni activa el modo sin conexión:
  1. Copia el certificado raíz de la CA:
     `docker compose -f docker-compose.yml -f docker-compose.https.yml cp caddy:/data/caddy/pki/authorities/local/root.crt caddy-root.crt`.
  2. Pásalo al móvil e instálalo:
     - **Android:** Ajustes › Seguridad › Cifrado y credenciales › Instalar un certificado › Certificado de CA.
     - **iOS:** abre el fichero para instalar el perfil y activa la confianza total en Ajustes › General ›
       Información › Ajustes de confianza de certificados.

La CA se guarda en el volumen `caddy-data`: el certificado raíz sigue siendo el mismo tras reiniciar, así que basta
con instalarlo una vez. El puerto 8080 de Nginx sigue publicado por HTTP para el uso en el propio ordenador. Detrás de
Caddy, el límite de intentos de login es común a todos los usuarios, porque Nginx ve todas las peticiones con la IP
de Caddy (D-47).

### Operación

```bash
docker compose logs -f user-service          # logs de un servicio
docker compose restart wod-service           # reiniciar un servicio
docker compose down                          # parar (conserva los datos)
docker compose down -v                       # parar y BORRAR las bases de datos
```

Para conectarse a una base de datos con Adminer: sistema *PostgreSQL*, servidor `postgres-users` (o
`postgres-wods`), usuario, contraseña y base de datos de `.env`.

## 2. Desarrollo local sin Docker

### Requisitos

- JDK 17 o posterior (el código se compila con `--release 17`). Maven no hace falta: cada servicio trae su
  *wrapper* (`./mvnw`).
- Node.js 22.12+ y npm.
- PostgreSQL 16 con dos bases de datos, por ejemplo:

```sql
CREATE USER wodtracker_users WITH PASSWORD 'dev-users-password';
CREATE DATABASE wodtracker_users OWNER wodtracker_users;
CREATE USER wodtracker_wods WITH PASSWORD 'dev-wods-password';
CREATE DATABASE wodtracker_wods OWNER wodtracker_wods;
```

- Opcional: Mailpit (`docker run -p 8025:8025 -p 1025:1025 axllent/mailpit`) para ver los emails.

### Servicios

Cada servicio lee la conexión de `DB_URL`, `DB_USERNAME` y `DB_PASSWORD`; el esquema lo crea Flyway al arrancar.

```bash
# Terminal 1 - user-service (http://localhost:8081)
cd user-service
export DB_URL=jdbc:postgresql://localhost:5432/wodtracker_users DB_USERNAME=wodtracker_users \
       DB_PASSWORD=dev-users-password JWT_SECRET=dev-only-secret-change-me-0123456789abcdef0123456789 \
       ADMIN_EMAIL=admin@crossfit.local ADMIN_PASSWORD='Admin1234!' WOD_SERVICE_URL=http://localhost:8082
./mvnw spring-boot:run

# Terminal 2 - wod-service (http://localhost:8082)
cd wod-service
export DB_URL=jdbc:postgresql://localhost:5432/wodtracker_wods DB_USERNAME=wodtracker_wods \
       DB_PASSWORD=dev-wods-password JWT_SECRET=dev-only-secret-change-me-0123456789abcdef0123456789
./mvnw spring-boot:run

# Terminal 3 - frontend (http://localhost:5173)
cd frontend
npm ci
npm run dev
```

Las dos instancias deben usar el **mismo** `JWT_SECRET`. Para cargar los datos de ejemplo añade
`SPRING_PROFILES_ACTIVE=demo` (y `DEMO_USER_PASSWORD` en user-service) a los dos servicios.

El servidor de Vite reenvía `/api` a los servicios con el mismo enrutado que Nginx (incluido el `404` de
`/api/internal`); si los servicios están en otros puertos, define `USER_SERVICE_URL` y `WOD_SERVICE_URL` antes de
`npm run dev`. Los servicios permiten CORS desde `http://localhost:5173` (`CORS_ALLOWED_ORIGINS`).

La documentación interactiva está en <http://localhost:8081/swagger-ui.html> y
<http://localhost:8082/swagger-ui.html>: obtén un token con `POST /api/auth/login` y pulsa **Authorize**.

### Tests

```bash
cd user-service && ./mvnw verify   # H2 en modo PostgreSQL, no necesita base de datos
cd wod-service  && ./mvnw verify
cd frontend     && npm run lint && npm run test -- --coverage && npm run build
```

Los informes de cobertura quedan en `*/target/site/jacoco/index.html` y `frontend/coverage/index.html`.

## 3. Problemas frecuentes

| Síntoma | Causa y solución |
|---|---|
| `required variable ... is missing a value` al hacer `docker compose up` | Falta `.env` o una variable obligatoria: `cp .env.example .env` |
| Un servicio se reinicia con `JWT_SECRET es obligatorio y debe tener al menos 32 bytes` | Secreto vacío o corto en `.env` |
| `401` en todas las peticiones tras cambiar `JWT_SECRET` | Los tokens antiguos ya no son válidos: vuelve a iniciar sesión |
| El atleta demo no tiene datos | Su id no es `DEMO_USER_ID` (base de datos con usuarios previos): ajusta la variable o usa `docker compose down -v` |
| No llegan los emails | Revisa Mailpit (<http://localhost:8025>); un fallo de envío solo se registra en el log y no impide el registro |
| El puerto 8080 está ocupado | Cambia `FRONTEND_PORT` en `.env` |

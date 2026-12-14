# Historias de usuario y trazabilidad

Actores: **Usuario** (atleta, rol `USER`) y **Administrador** (rol `ADMIN`, que además puede hacer todo lo del
usuario). Salvo HU-01, todas las historias requieren una sesión iniciada: sin token o con un token caducado la API
responde `401` y la SPA lleva al inicio de sesión.

Convenciones de los flujos alternativos: **validación** = datos incorrectos (el formulario los marca antes de
enviar y la API responde `400` con el error en cada campo); **inexistente** = el recurso no existe (`404`);
**sin permisos** = rol insuficiente o recurso de otro usuario (`403`).

## Historias del usuario

### HU-01 · Iniciar sesión
- **Actor:** usuario (también administrador).
- **Precondiciones:** tener una cuenta con el email confirmado: registro (RF-01) y enlace del email de bienvenida,
  o alta por un administrador.
- **Flujo principal:**
  1. El usuario abre `/login`, introduce email y contraseña y pulsa "Iniciar sesión".
  2. El sistema verifica las credenciales (BCrypt), emite un JWT válido 8 h y guarda la sesión en el navegador.
  3. Se muestra el WOD del día (o la página que el usuario intentaba abrir).
- **Flujos alternativos:**
  - Validación: email con formato incorrecto o campos vacíos → mensajes junto a cada campo.
  - Credenciales incorrectas o email inexistente → "Email o contraseña incorrectos" (`401`, sin revelar si el email
    existe).
  - Email sin confirmar (contraseña correcta) → aviso "Confirma tu email…" (`403`) con el botón "Reenviar el email
    de confirmación", que envía un enlace nuevo.
  - Tras registrarse, la SPA pide confirmar el email en lugar de abrir la sesión. El enlace del email abre
    `/verify-email`, que activa la cuenta; un enlace usado o caducado permite pedir otro.
  - Sesión caducada → la SPA vuelve al login con el aviso "Tu sesión ha caducado" y, al entrar, regresa a la página
    anterior.
  - Ya autenticado → `/login` redirige al WOD del día.

### HU-02 · Consultar el WOD del día
- **Actor:** usuario.
- **Precondiciones:** sesión iniciada.
- **Flujo principal:**
  1. El usuario abre "WOD del día" (`/`).
  2. El sistema muestra la fecha en español y una tarjeta por cada WOD aprobado de hoy (zona `APP_TIMEZONE`) con
     nombre, tipo, descripción con saltos de línea y "Añadir resultado" o "Ver mi resultado".
- **Flujos alternativos:**
  - No hay WOD hoy → estado vacío con enlaces a WODs y benchmarks.
  - Error de red o del servidor → mensaje y botón "Reintentar".
  - WOD no aprobado → no aparece para los atletas (un `GET /api/wods/{id}` devuelve `404`).
  - El catálogo completo (`/wods`) permite filtrar por fechas y tipo; `from > to` → `400`.

### HU-03 · Registrar resultado de WOD
- **Actor:** usuario.
- **Precondiciones:** sesión iniciada; WOD aprobado con fecha de hoy o pasada.
- **Flujo principal:**
  1. Desde la tarjeta del WOD pulsa "Añadir resultado" (`/wods/{id}/result`).
  2. El formulario muestra los campos de su tipo: tiempo (minutos y segundos) en For Time, rondas y repeticiones
     extra en AMRAP o rondas en EMOM, más el peso opcional, y enseña cómo se guardará (`04:05 @ 40kg`).
  3. Pulsa "Guardar resultado": el sistema valida el formato y lo guarda; la tarjeta pasa a "Ver mi resultado".
- **Flujos alternativos:**
  - Validación: campos vacíos, segundos > 59, resultado cero o peso fuera de rango → errores por campo; formato no
    válido según el tipo → `400` en `errors.result`.
  - Ya tiene resultado en ese WOD → la vista lo muestra para editarlo (`PUT /api/results/{id}`) o eliminarlo;
    registrar otro devuelve `409`.
  - WOD de fecha futura → no se ofrece el botón y la API responde `400`.
  - Inexistente o no aprobado → `404`.
  - Sin permisos: editar o borrar el resultado de otro usuario → `403`.
  - El histórico (`/history`) lista los resultados paginados y permite editarlos o borrarlos tras confirmar.

### HU-04 · Consultar benchmarks
- **Actor:** usuario.
- **Precondiciones:** sesión iniciada.
- **Flujo principal:**
  1. Abre "Benchmarks": tarjetas con nombre, tipo y su mejor marca (o "Sin marcas todavía").
  2. Al entrar en uno ve la descripción, el formulario de resultado, su histórico y la gráfica de evolución.
- **Flujos alternativos:**
  - Inexistente → `404` y mensaje en la vista.
  - Menos de dos resultados → se pide registrar al menos dos para dibujar la gráfica.
  - Error de red → mensaje y "Reintentar".

### HU-05 · Registrar resultado en un benchmark
- **Actor:** usuario.
- **Precondiciones:** sesión iniciada; el benchmark existe.
- **Flujo principal:**
  1. En el detalle del benchmark completa el formulario (mismos campos que un WOD de su tipo) y pulsa "Registrar
     resultado".
  2. El sistema lo guarda con su puntuación; se actualizan el histórico, la gráfica y la mejor marca.
  3. Si el resultado mejora su mejor marca, la aplicación lo celebra con un aviso «¡Nuevo PR!» que muestra la marca
     anterior.
- **Flujos alternativos:**
  - Validación / formato no válido → errores por campo (`400`).
  - Inexistente → `404`.
  - Sin permisos: borrar el resultado de otro usuario → `403`.
  - Puede repetirse el benchmark tantas veces como se quiera; cada resultado se puede borrar tras confirmar.

### HU-06 · Registrar récords personales
- **Actor:** usuario.
- **Precondiciones:** sesión iniciada.
- **Flujo principal:**
  1. Abre "Récords": ve su mejor marca por ejercicio.
  2. Elige ejercicio, introduce el peso y pulsa "Registrar marca".
  3. El sistema la guarda, actualiza las mejores marcas y muestra la gráfica del peso en el tiempo del ejercicio
     seleccionado. Si supera su mejor marca, la aplicación muestra el aviso «¡Nuevo PR!» con los kilos de mejora.
  4. En la calculadora de porcentajes elige un ejercicio y ve las cargas del 50 al 100 % de su 1RM. El 1RM es, de
     partida, su mejor marca y se puede cambiar. La calculadora también acepta otro porcentaje y redondea las cargas a
     múltiplos de 2,5 kg o 1 kg, o las deja sin redondear.
- **Flujos alternativos:**
  - Validación: peso vacío, ≤ 0, > 999,99 o con más de 2 decimales; ejercicio desconocido → `400`.
  - Inexistente → `404`.
  - Sin permisos: editar o borrar una marca de otro usuario → `403`.

### HU-07 · Modificar perfil (datos y contraseña)
- **Actor:** usuario.
- **Precondiciones:** sesión iniciada.
- **Flujo principal:**
  1. Abre "Perfil": ve su email (solo lectura), nombre, peso y altura.
  2. Pulsa "Editar perfil", cambia los datos y pulsa "Guardar cambios".
  3. En "Cambiar contraseña" introduce la actual y la nueva dos veces; el sistema verifica la actual y la cambia.
- **Flujos alternativos:**
  - Validación: nombre vacío, peso o altura fuera de rango, contraseña nueva de menos de 8 caracteres o que no
    coincide → errores por campo.
  - Contraseña actual incorrecta o nueva igual a la actual → `400` junto al campo correspondiente.
  - El email no se puede cambiar (la API lo ignora).
  - La cuenta ya no existe (eliminada por un administrador) → `404`.

### HU-08 · Proponer WOD
- **Actor:** usuario.
- **Precondiciones:** sesión iniciada.
- **Flujo principal:**
  1. Abre "Proponer WOD" ("Nueva propuesta — Sugiere un WOD para que el administrador lo revise").
  2. Indica nombre, tipo y descripción y pulsa "Enviar propuesta".
  3. La propuesta queda `PENDING` y aparece en "Mis propuestas" con su estado.
- **Flujos alternativos:**
  - Validación: nombre o descripción vacíos o demasiado largos, tipo no válido → errores por campo.
  - Solo ve sus propias propuestas (`/api/proposals/me`); no hay acceso a las de otros.

## Historias del administrador

### HU-09 / HU-10 / HU-11 · Crear, modificar y eliminar WOD
- **Actor:** administrador.
- **Precondiciones:** sesión con rol `ADMIN`.
- **Flujo principal:**
  1. Abre "Administración › WODs": tabla filtrable y paginada con fecha, nombre, tipo y estado (publicado o
     borrador).
  2. Crear: "Nuevo WOD" → nombre, tipo, fecha, descripción y "Publicado" → se guarda.
  3. Modificar: "Editar" → cambia los datos → se guardan.
  4. Eliminar: "Eliminar" → confirma → se borran el WOD y sus resultados.
- **Flujos alternativos:**
  - Validación: campos obligatorios vacíos o demasiado largos, tipo o fecha no válidos → `400`.
  - Cambiar el tipo de un WOD que ya tiene resultados → `409`.
  - Inexistente → `404`.
  - Sin permisos: un atleta recibe `403` en `POST/PUT/DELETE /api/wods` y no ve el menú de administración (las
    rutas `/admin/**` lo devuelven al WOD del día).

### HU-12 · Gestionar benchmarks
- **Actor:** administrador.
- **Precondiciones:** sesión con rol `ADMIN`.
- **Flujo principal:** en "Administración › Benchmarks" crea, edita o elimina (tras confirmar) benchmarks con nombre,
  tipo y descripción. Se parte de los diez clásicos sembrados por Flyway.
- **Flujos alternativos:**
  - Validación → `400`; nombre repetido (sin distinguir mayúsculas) → `409`; cambiar el tipo con resultados → `409`.
  - Inexistente → `404`; sin permisos → `403`.

### HU-13 · Gestionar usuarios
- **Actor:** administrador.
- **Precondiciones:** sesión con rol `ADMIN`.
- **Flujo principal:**
  1. En "Administración › Usuarios" ve la tabla paginada y busca por nombre o email.
  2. Crear (RF-14): "Nuevo usuario" → nombre, email, contraseña, rol, peso y altura.
  3. Editar: nombre, peso, altura y rol.
  4. Eliminar (RF-15): confirma → se eliminan el usuario y todos sus datos en wod-service.
- **Flujos alternativos:**
  - Validación → `400`; email ya registrado → `409` junto al campo.
  - Eliminarse a sí mismo o quitarse el rol `ADMIN` → `409` (el botón aparece deshabilitado en su fila).
  - Dejar el sistema sin administradores → `409`.
  - wod-service no disponible o falla → `502` y el usuario **no** se elimina.
  - Inexistente → `404`; ordenar por un campo no permitido → `400`; sin permisos → `403`.

### HU-14 / HU-15 · Aprobar y rechazar propuesta de WOD
- **Actor:** administrador.
- **Precondiciones:** sesión con rol `ADMIN`; propuesta `PENDING`.
- **Flujo principal:**
  1. En "Administración › Propuestas" (pendientes por defecto) ve cada propuesta con su autor.
  2. Aprobar: elige la fecha (hoy por defecto) → la propuesta pasa a `APPROVED` y se crea, en la misma transacción,
     un WOD publicado con su nombre, tipo y descripción.
  3. Rechazar: confirma → la propuesta pasa a `REJECTED`.
- **Flujos alternativos:**
  - Propuesta ya revisada → `409`.
  - Inexistente → `404`; sin permisos → `403`.
  - Si el autor ya no existe o no se puede cargar la lista de usuarios, se muestra "Usuario #id".

## Trazabilidad

### Requisitos funcionales

| Requisito | Endpoints | Vistas | Tests |
|---|---|---|---|
| RF-01 Registro | `POST /api/auth/register` | `RegisterView` | `AuthServiceTest`, `AuthControllerTest.register*`, `UserServiceIntegrationTest.athleteRegistersLogsInAndManagesOwnProfile`, `.duplicatedRegistrationIsRejected`, `WelcomeMailServiceTest`, `validation.test.js`, `athleteViews.test.js › RegisterView`, `smoke-test.sh` (email en Mailpit, job `e2e`) |
| RF-02 Autenticación | `POST /api/auth/login` | `LoginView` | `AuthServiceTest.login*`, `JwtTokenServiceTest`, `AuthControllerTest.login*`, `UserServiceIntegrationTest.initialAdministratorCanLogIn`, `.tamperedTokenIsRejected`, `auth.test.js`, `client.test.js`, `LoginView.test.js` |
| RF-03 Consultar WODs | `GET /api/wods`, `/api/wods/today`, `/api/wods/{id}` | `TodayView`, `WodsView` | `WodServiceTest`, `WodControllerTest`, `WodRepositoryTest`, `WodServiceIntegrationTest.athletesOnlySeeApprovedWods`, `WodCard.test.js`, `athleteViews.test.js › TodayView, WodsView` |
| RF-04 Registrar resultados | `POST /api/wods/{id}/results`, `PUT/DELETE /api/results/{id}` | `WodResultView` | `ResultFormatTest`, `ResultServiceTest`, `ResultControllerTest`, `WodServiceIntegrationTest.athleteCompletesTodaysWodAndManagesTheResult`, `resultFormat.test.js`, `ResultForm.test.js`, `athleteViews.test.js › WodResultView` |
| RF-05 Histórico | `GET /api/results/me` | `HistoryView` | `ResultServiceTest.history*`, `WodRepositoryTest.resultQueriesPerUser`, `ResultControllerTest.historyOfTheCaller`, `athleteViews.test.js › HistoryView` |
| RF-06 Consultar benchmarks | `GET /api/benchmarks`, `/api/benchmarks/{id}` | `BenchmarksView`, `BenchmarkDetailView` | `BenchmarkServiceTest`, `BenchmarkControllerTest`, `TrainingDataRepositoryTest.classicBenchmarksAreSeededWithTheirType`, `trainingViews.test.js › BenchmarksView` |
| RF-07 Resultados de benchmarks | `POST /api/benchmarks/{id}/results`, `GET /api/benchmarks/{id}/results/me`, `DELETE /api/benchmark-results/{id}` | `BenchmarkDetailView` | `BenchmarkResultServiceTest`, `BenchmarkControllerTest`, `TrainingFeaturesIntegrationTest.athleteTracksBenchmarkProgress`, `trainingViews.test.js › BenchmarkDetailView`, `personalBest.test.js` |
| RF-08 Récords personales | `GET /api/exercises`, `GET /api/personal-records/me[/best]`, `POST /api/personal-records`, `PUT/DELETE /api/personal-records/{id}` | `PersonalRecordsView` | `PersonalRecordServiceTest`, `PersonalRecordControllerTest`, `TrainingDataRepositoryTest.personalRecordQueries`, `TrainingFeaturesIntegrationTest.athleteLogsPersonalRecords`, `stores.test.js › prs`, `trainingViews.test.js › PersonalRecordsView`, `personalBest.test.js`, `percentages.test.js`, `PercentageCalculator.test.js` |
| RF-09 Gráficas de evolución | `GET /api/benchmarks/{id}/results/me` (`score`), `GET /api/personal-records/me?exercise=`, `GET /api/stats/me` | `BenchmarkDetailView`, `PersonalRecordsView`, `StatsView` (`ProgressChart`, `ActivityChart`) | `StatsServiceTest`, `charts.test.js`, `trainingViews.test.js › BenchmarkDetailView, PersonalRecordsView, StatsView` |
| RF-10/11/12 CRUD de WODs | `POST /api/wods`, `PUT/DELETE /api/wods/{id}` | `AdminWodsView` | `WodServiceTest.create*/update*/delete*`, `WodControllerTest.athletesCannotManageWods`, `.adminCreatesWod`, `WodServiceIntegrationTest.administratorManagesWodsAndDeletingOneRemovesItsResults`, `adminViews.test.js › AdminWodsView` |
| RF-13 Gestión de benchmarks | `POST /api/benchmarks`, `PUT/DELETE /api/benchmarks/{id}` | `AdminBenchmarksView` | `BenchmarkServiceTest.create*/update*/delete*`, `BenchmarkControllerTest.athletesCannotManageBenchmarks`, `TrainingFeaturesIntegrationTest.administratorManagesBenchmarks`, `adminViews.test.js › AdminBenchmarksView` |
| RF-14 Alta de usuarios por el admin | `POST /api/admin/users` | `AdminUsersView` | `UserAdminServiceTest.create*`, `UserAdminControllerTest.createReturns201WithLocation`, `.createWithUnknownRoleListsAllowedValues`, `UserServiceIntegrationTest.administratorManagesUsers`, `adminViews.test.js › AdminUsersView` |
| RF-15 Baja de usuarios por el admin | `DELETE /api/admin/users/{id}` → `DELETE /api/internal/users/{id}/data` | `AdminUsersView` | `UserAdminServiceTest.delete*`, `WodServiceClientTest`, `UserServiceIntegrationTest.userIsKeptWhenWodServiceCannotDeleteTheirData`, `InternalUserDataControllerTest`, `UserDataServiceTest`, `TrainingFeaturesIntegrationTest.statsAndUserDeletionCoverEveryKindOfData`, `scripts/smoke-test.sh` |

Además, los tests de Playwright recorren estos requisitos en Chrome contra la pila completa:

- `e2e/athlete.spec.js` cubre RF-01, RF-03, RF-04, RF-05, RF-07, RF-08 y HU-08;
- `e2e/admin.spec.js` cubre RF-02, RF-10, HU-14 y RF-15.

### Historias de usuario

| Historia | Requisitos | Endpoints | Vistas | Tests |
|---|---|---|---|---|
| HU-01 Iniciar sesión | RF-02 | `POST /api/auth/login` | `LoginView` | ver RF-02; `router.test.js` (redirecciones de sesión) |
| HU-02 WOD del día | RF-03 | `GET /api/wods/today` | `TodayView` | `WodServiceTest.today*`, `WodControllerTest.today`, `athleteViews.test.js › TodayView` |
| HU-03 Resultado de WOD | RF-04, RF-05 | `POST /api/wods/{id}/results`, `GET /api/results/me`, `PUT/DELETE /api/results/{id}` | `WodResultView`, `HistoryView` | ver RF-04 y RF-05 |
| HU-04 Consultar benchmarks | RF-06 | `GET /api/benchmarks[/{id}]` | `BenchmarksView`, `BenchmarkDetailView` | ver RF-06 |
| HU-05 Resultado de benchmark | RF-07, RF-09 | `POST /api/benchmarks/{id}/results`, `GET /api/benchmarks/{id}/results/me` | `BenchmarkDetailView` | ver RF-07 |
| HU-06 Récords personales | RF-08, RF-09 | `/api/personal-records/**`, `/api/exercises` | `PersonalRecordsView`, `PercentageCalculator` | ver RF-08 |
| HU-07 Modificar perfil | — | `GET/PUT /api/users/me`, `PUT /api/users/me/password` | `ProfileView` | `ProfileServiceTest`, `ProfileControllerTest`, `UserServiceIntegrationTest.athleteRegistersLogsInAndManagesOwnProfile`, `athleteViews.test.js › ProfileView` |
| HU-08 Proponer WOD | — | `POST /api/proposals`, `GET /api/proposals/me` | `ProposeView` | `ProposalServiceTest.createStartsPending`, `.mineReturnsOwnProposals`, `ProposalControllerTest.athleteProposesWod`, `athleteViews.test.js › ProposeView` |
| HU-09/10/11 Crear, modificar, eliminar WOD | RF-10/11/12 | `POST /api/wods`, `PUT/DELETE /api/wods/{id}` | `AdminWodsView` | ver RF-10/11/12 |
| HU-12 Gestionar benchmarks | RF-13 | `POST /api/benchmarks`, `PUT/DELETE /api/benchmarks/{id}` | `AdminBenchmarksView` | ver RF-13 |
| HU-13 Gestionar usuarios | RF-14, RF-15 | `GET/POST /api/admin/users`, `GET/PUT/DELETE /api/admin/users/{id}` | `AdminUsersView` | ver RF-14 y RF-15; `UserAdminServiceTest.update*`, `.list*`, `UserServiceIntegrationTest.administratorCannotDeleteOrDemoteThemself` |
| HU-14/15 Aprobar y rechazar propuesta | — | `GET /api/admin/proposals`, `POST /api/admin/proposals/{id}/approve`, `.../reject` | `AdminProposalsView` | `ProposalServiceTest.approve*`, `.reject*`, `.reviewedProposalsCannotBeReviewedAgain`, `ProposalControllerTest`, `TrainingDataRepositoryTest.proposalQueries`, `TrainingFeaturesIntegrationTest.approvedProposalBecomesTodaysWod`, `adminViews.test.js › AdminProposalsView` |

### Control de acceso (USER → 403)

| Caso | Tests |
|---|---|
| Endpoints de administración de usuarios (listar, ver, crear, editar, eliminar) | `UserAdminControllerTest.regularUsersGet403` (5 endpoints), `UserServiceIntegrationTest.athleteTokenIsForbiddenOnAdministration` |
| Crear, modificar y eliminar WODs | `WodControllerTest.athletesCannotManageWods`, `WodServiceIntegrationTest.administratorManagesWodsAndDeletingOneRemovesItsResults` |
| Crear, modificar y eliminar benchmarks | `BenchmarkControllerTest.athletesCannotManageBenchmarks`, `TrainingFeaturesIntegrationTest.administratorManagesBenchmarks` |
| Listar, aprobar y rechazar propuestas | `ProposalControllerTest.athletesCannotReviewProposals`, `TrainingFeaturesIntegrationTest.approvedProposalBecomesTodaysWod`, `smoke-test.sh` |
| API interna de borrado de datos | `InternalUserDataControllerTest.athletesCannotDeleteData`, `WodServiceIntegrationTest.internalEndpointDeletesOnlyTheDataOfTheUser` |
| Resultados de WOD de otro usuario | `ResultServiceTest.otherUsersCannotUpdateOrDelete`, `ResultControllerTest.otherUsersGet403`, `WodServiceIntegrationTest.athleteCompletesTodaysWodAndManagesTheResult` |
| Resultados de benchmark de otro usuario | `BenchmarkResultServiceTest.onlyTheOwnerDeletesAResult`, `BenchmarkControllerTest.benchmarkResultsCanOnlyBeDeletedByTheirOwner`, `TrainingFeaturesIntegrationTest.athleteTracksBenchmarkProgress` |
| Récords de otro usuario | `PersonalRecordServiceTest.otherUsersCannotChangeRecords`, `PersonalRecordControllerTest.otherUsersGet403`, `TrainingFeaturesIntegrationTest.athleteLogsPersonalRecords` |
| Rutas de administración en la SPA | `router.test.js` ("lets athletes in, but not into the administration"), `AppLayout.test.js` |

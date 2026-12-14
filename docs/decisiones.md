# Registro de decisiones

Decisiones tomadas durante la implementación cuando la especificación era ambigua o no cubría un caso. Formato:
**contexto → decisión → alternativa descartada**.

## Generales y de repositorio

### D-01. Raíz del repositorio
- **Contexto:** la especificación muestra la estructura bajo una carpeta `wodtracker/`, pero el repositorio ya
  existe como `crossfit/` con `docs/` dentro.
- **Decisión:** la raíz del repositorio es la carpeta actual; `user-service/`, `wod-service/`, `frontend/`, etc.
  cuelgan directamente de ella. El nombre visible del producto es *crossfit*, como el repositorio (D-49); los
  identificadores técnicos conservan `wodtracker` (paquetes `com.wodtracker.*`, imágenes `wodtracker-<servicio>`,
  BDs `wodtracker_*`).
- **Descartado:** crear una subcarpeta `wodtracker/`, que añadiría un nivel sin aportar nada.

### D-02. Maven Wrapper y versión de Java
- **Contexto:** se exige Java 17 y Maven; el entorno de desarrollo puede no tener Maven instalado o usar un JDK más
  nuevo.
- **Decisión:** cada servicio incluye Maven Wrapper (`mvnw`, Maven 3.9.16) y compila con `--release 17`
  (`java.version=17`), de modo que el bytecode es Java 17 aunque se use un JDK posterior. Docker y CI usan
  Temurin 17. Los procesadores de anotaciones (Lombok, configuration-processor) se declaran explícitamente en
  `maven-compiler-plugin`, necesario desde JDK 23.
- **Descartado:** exigir una instalación global de Maven.

### D-03. Commits por fase
- **Contexto:** la regla 3 pide un commit por fase *si el directorio es un repositorio git*.
- **Decisión:** el directorio no era un repositorio git al empezar, así que se trabajó sin commits (inicializar git
  corresponde al propietario del repositorio). Al terminar, a petición del propietario, se ejecutó `git init` y se
  creó un commit por fase (Conventional Commits). Cada commit contiene el estado del repositorio al cerrar su fase,
  reconstruido a partir del registro de la sesión de trabajo, y lleva como fecha de autoría la de cierre de la fase.
- **Descartado:** inicializar git por iniciativa propia al empezar, o un único commit con todo el trabajo.

### D-04. Variables de entorno obligatorias
- **Contexto:** no puede haber secretos en el código, pero `docker compose up` debe arrancar sin pasos manuales
  más allá de la configuración.
- **Decisión:** `.env.example` documenta todas las variables con valores válidos solo para desarrollo. Los
  secretos (`JWT_SECRET`, contraseñas de BD y de administrador) usan la sintaxis `${VAR:?mensaje}` en Compose, de
  modo que si falta `.env` el arranque falla con un mensaje claro. Arranque: `cp .env.example .env` + `docker
  compose ... up`. Los servicios no tienen valor por defecto para `JWT_SECRET`: si falta o mide menos de 32 bytes
  no arrancan.
- **Descartado:** valores por defecto de secretos dentro de `docker-compose.yml` o `application.yml`.

### D-05. Nombres de las variables de BD
- **Contexto:** se piden "credenciales de ambas BDs" sin nombres concretos.
- **Decisión:** `.env` usa `USERS_DB_NAME/USER/PASSWORD` y `WODS_DB_NAME/USER/PASSWORD`; cada servicio lee las
  genéricas `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, que Compose rellena a partir de las anteriores. Así el código
  de los servicios no conoce la existencia del otro.
- **Descartado:** que cada servicio lea variables con el prefijo del otro.

## user-service

### D-06. Contenido y validez del JWT
- **Contexto:** la especificación fija los claims (`sub`, `email`, `name`, `role`, `iat`, `exp`) y el secreto HS256
  compartido, pero no qué ocurre si el secreto es débil ni cómo se refleja un cambio de rol.
- **Decisión:** el token contiene exactamente esos claims (sin `iss`/`aud`, que obligarían a configurar ambos
  servicios sin aportar seguridad en un sistema con un único emisor). `JwtProperties` rechaza al arrancar un
  `JWT_SECRET` de menos de 32 bytes o una expiración no positiva. Como la sesión es *stateless*, el rol que se
  comprueba es el del token: un cambio de rol hecho por un administrador surte efecto cuando el usuario vuelve a
  iniciar sesión (como máximo, al caducar el token).
- **Descartado:** consultar el rol en BD en cada petición (rompe el modelo *stateless* y no serviría para
  wod-service, que no tiene acceso a la BD de usuarios) o mantener una lista de revocación.

### D-07. Respuesta del registro
- **Contexto:** no se especifica qué devuelve `POST /api/auth/register`.
- **Decisión:** `201 Created` con el perfil (`UserResponse`), sin token. El frontend inicia sesión a continuación
  con las mismas credenciales, de modo que el único punto que emite tokens es `POST /api/auth/login`.
- **Descartado:** devolver también un token, que duplicaría la lógica de emisión.

### D-08. Email de bienvenida
- **Contexto:** el envío debe ser asíncrono y su fallo no puede impedir el alta.
- **Decisión:** el registro publica `UserRegisteredEvent`; `WelcomeMailService` lo atiende con
  `@TransactionalEventListener(AFTER_COMMIT)` + `@Async`. Así nunca se envía un correo de un alta que haya hecho
  *rollback*, y cualquier `MailException` se registra en el log (con el id del usuario, no su email) y se descarta.
  El health check de correo está desactivado para que una caída de Mailpit no marque el servicio como *unhealthy*.
  Las altas hechas por un administrador no envían correo (la especificación lo asocia solo al registro). Desde
  D-50 este correo lleva el enlace para confirmar el email (`VerificationMailService`).
- **Descartado:** enviar el correo dentro de la transacción del alta.

### D-09. Administrador inicial
- **Contexto:** se crea "si no existe ningún admin" a partir de `ADMIN_EMAIL`/`ADMIN_PASSWORD`/`ADMIN_NAME`.
- **Decisión:** `AdminInitializer` (orden 1) solo actúa si no hay ningún `ADMIN`. Si ya existe un usuario normal con
  ese email, se le promueve a `ADMIN` conservando su contraseña. Si las variables no están definidas se registra un
  aviso y el servicio arranca igualmente (útil en desarrollo); si la contraseña tiene menos de 8 caracteres, el
  arranque falla con un mensaje claro.
- **Descartado:** fallar siempre que falten las variables (impediría arrancar el servicio aislado para pruebas) o
  sobrescribir la contraseña de un usuario existente.

### D-10. Protección de los administradores
- **Contexto:** "un admin no puede borrarse a sí mismo ni dejar el sistema sin admins".
- **Decisión:** `409 Conflict` si un administrador intenta eliminar su propia cuenta o quitarse a sí mismo el rol,
  y también si eliminar o degradar a otro administrador dejaría el sistema sin ninguno. La autodegradación se
  bloquea aunque existan otros administradores, por coherencia con la prohibición de autoeliminarse y porque su
  token seguiría diciendo `ADMIN` hasta caducar.
- **Descartado:** permitir la autodegradación cuando hay más administradores.

### D-11. Borrado de un usuario y sus datos (RF-15)
- **Contexto:** el usuario vive en `wodtracker_users` y sus datos de entrenamiento en `wodtracker_wods`; si
  wod-service falla, la eliminación no debe confirmarse.
- **Decisión:** dentro de una transacción, user-service borra el usuario y hace `flush` (para detectar cualquier
  problema local antes de tocar el otro servicio), llama a `DELETE /api/internal/users/{id}/data` reenviando el JWT
  del administrador y, si la llamada falla (error HTTP, red o *timeout*: 3 s de conexión, 10 s de lectura), lanza
  `UpstreamServiceException` → *rollback* + `502` con un mensaje que indica que el usuario no se ha eliminado. El
  endpoint interno es idempotente (borrar los datos de un usuario sin datos no es un error), así que el
  administrador puede reintentar sin riesgo. Queda una ventana mínima (fallo del *commit* local después de que
  wod-service haya borrado) en la que el usuario seguiría existiendo sin datos; se acepta frente a la complejidad de
  una saga o un *outbox*.
- **Descartado:** llamar primero a wod-service y borrar después sin transacción, o un mecanismo de eventos
  asíncronos con reintentos.

### D-12. Paginación y ordenación
- **Contexto:** los listados deben ser paginados con `page`, `size`, `sort` y "respuesta Page".
- **Decisión:** las respuestas paginadas usan el DTO `PageResponse` (`content`, `page` en base 0, `size`,
  `totalElements`, `totalPages`, `first`, `last`) en lugar de serializar `PageImpl`, cuyo JSON Spring Data no
  garantiza estable. Tamaño por defecto 20, máximo 100. En `/api/admin/users` solo se admite ordenar por `id`,
  `name`, `email` o `role` (400 en otro caso, para no ordenar por el hash de la contraseña). La búsqueda `q` escapa
  `%`, `_` y `\` para que se busquen literalmente.
- **Descartado:** `PagedModel` de Spring Data (anida los metadatos en `page`) y ordenación libre.

### D-13. Login sin enumeración de usuarios
- **Contexto:** un 401 distinto para "email inexistente" y "contraseña incorrecta" revelaría qué emails están
  registrados.
- **Decisión:** ambos casos devuelven el mismo `401 Email o contraseña incorrectos` y, si el email no existe, se
  compara igualmente la contraseña contra un hash BCrypt señuelo para igualar el tiempo de respuesta. El registro sí
  informa de email duplicado (409), porque el usuario necesita saberlo y la especificación lo pide.
- **Descartado:** mensajes de error diferenciados.

### D-14. Reglas de validación de usuario
- **Contexto:** se pide contraseña ≥ 8 caracteres y validación en frontend y backend, sin más detalle.
- **Decisión:** contraseña de 8 a 72 caracteres (72 bytes es el máximo que BCrypt tiene en cuenta), email con
  dominio con punto (`ana@box.es`) y como máximo 255 caracteres, nombre obligatorio de hasta 120, peso en (0, 500] kg
  y altura en (0, 300] cm, ambos opcionales. El email se guarda recortado y en minúsculas, también en el login. Al
  cambiar la contraseña, un `currentPassword` incorrecto o un `newPassword` igual al actual devuelven 400 con el
  error en el campo correspondiente (el usuario está autenticado, no es un 401).
- **Descartado:** reglas de complejidad de contraseña no pedidas por la especificación.

### D-15. Atleta del perfil `demo`
- **Contexto:** wod-service debe sembrar resultados y PRs de un usuario de prueba que vive en otra BD.
- **Decisión:** con el perfil `demo`, `DemoUserInitializer` (orden 2, después del administrador) crea el atleta
  `DEMO_USER_EMAIL`, que en una instalación limpia recibe el id 2. wod-service asocia sus datos de ejemplo a
  `DEMO_USER_ID` (2 por defecto). Si el id asignado no coincide, se registra un aviso explicando cómo corregirlo.
- **Descartado:** una llamada entre servicios para averiguar el id (acoplaría el arranque de ambos servicios).

### D-16. Configuración de los tests
- **Contexto:** los tests necesitan H2 y valores de prueba sin duplicar todo `application.yml`.
- **Decisión:** `src/test/resources/config/application.yml` solo sobrescribe la BD (H2 en modo PostgreSQL con
  Flyway, la misma migración que en producción) y los valores `app.*` de prueba; Spring Boot lo carga por encima
  del `application.yml` principal. El SMTP y wod-service se sustituyen por *mocks* en los tests de integración.
- **Descartado:** un perfil `test` que habría que activar en cada clase.

## wod-service

### D-17. Esquema completo en `V1__init.sql`
- **Contexto:** se piden dos migraciones por servicio (`V1__init.sql` esquema, `V2__seed.sql` datos) y la
  implementación de wod-service se reparte en dos fases.
- **Decisión:** `V1__init.sql` crea desde el principio las seis tablas del modelo (Figura 3.1), con los índices
  pedidos y restricciones `CHECK` para los enumerados y el peso de los PRs (> 0). Las columnas `user_id` no tienen
  clave foránea porque el usuario vive en otra base de datos (ver D-11).
- **Descartado:** añadir migraciones `V3`, `V4`… por fase, que no aportan nada en un proyecto sin despliegues
  previos.

### D-18. Formato canónico de los resultados
- **Contexto:** el formato (`mm:ss`, `R+r`, `R` y sufijo ` @ Nkg`) es obligatorio, pero no se precisan límites ni
  si se toleran variantes.
- **Decisión:** `ResultFormat` acepta variantes razonables y guarda siempre la forma canónica: espacios
  sobrantes, minutos de una cifra (`5:30` → `05:30`), ceros a la izquierda (`007+03` → `7+3`), `KG` en mayúsculas y
  coma decimal (`42,50 kg` → `42.5kg`). Límites: hasta 4 cifras de minutos o rondas, segundos 00–59, como máximo 999
  repeticiones extra (para que `R × 1000 + r` conserve el orden) y peso de 0,01 a 999,99 kg con dos decimales como
  máximo. El resultado debe ser mayor que cero (`00:00`, `0+0` y `0` se rechazan). Un formato incorrecto devuelve 400
  con el mensaje en `errors.result`. La comparación ("mejor resultado") vive en `ScoreKind`, compartido por los tipos
  de WOD y de benchmark.
- **Descartado:** un formato estricto que rechace `5:30`, que solo complicaría el uso de la API.

### D-19. Un resultado por atleta y WOD
- **Contexto:** la pantalla del WOD del día muestra "Añadir resultado" o "Ver mi resultado si ya registró".
- **Decisión:** cada atleta tiene como máximo un resultado por WOD (restricción `uk_results_user_wod`). Un segundo
  registro devuelve `409` y el resultado se corrige con `PUT /api/results/{id}`. Las respuestas de WOD incluyen
  `myResult` (id, resultado y fecha del resultado del usuario autenticado, o `null`) para que el frontend sepa qué
  botón mostrar sin otra petición. La repetición a lo largo del tiempo se modela con los benchmarks.
- **Descartado:** permitir varios resultados por WOD, lo que haría ambiguo "mi resultado".

### D-20. Reglas sobre WODs y resultados
- **Contexto:** la especificación no dice qué pasa con WODs futuros, no aprobados o cuyo tipo cambia.
- **Decisión:**
  - Un atleta no ve los WODs con `approved=false`: en el listado no aparecen y `GET /api/wods/{id}` o registrar un
    resultado en ellos devuelve `404` (como si no existieran). Los administradores los ven todos.
  - No se puede registrar un resultado en un WOD con fecha futura (`400`).
  - No se puede cambiar el tipo de un WOD que ya tiene resultados (`409`), porque esos resultados dejarían de
    cumplir el formato del nuevo tipo. Sí pueden cambiarse el resto de campos.
  - Borrar un WOD borra sus resultados mediante `ON DELETE CASCADE`.
  - "Hoy" se calcula con `LocalDate.now(clock)` en `APP_TIMEZONE`; el listado admite `from`/`to` inclusivos
    (`400` si `from > to`) y se ordena por defecto por fecha descendente.
- **Descartado:** responder `403` para los WODs no aprobados (revelaría su existencia).

### D-21. Marcas de tiempo
- **Contexto:** `created_at` es `TIMESTAMP` (sin zona) con valor por defecto `now()`.
- **Decisión:** la aplicación asigna `created_at` con `LocalDateTime.now(clock)` en la zona `APP_TIMEZONE`, de modo
  que las fechas mostradas y las estadísticas por semana coinciden con la hora local del box aunque el servidor o
  la BD usen UTC. El `DEFAULT now()` queda como red de seguridad para inserciones manuales. La API devuelve
  `createdAt` como fecha y hora local ISO-8601 (`2026-03-21T10:15:00`).
- **Descartado:** `TIMESTAMP WITH TIME ZONE`, que no respeta el modelo de datos de la especificación.

### D-22. Código común duplicado entre servicios
- **Contexto:** ambos servicios necesitan el mismo manejador de errores, la misma configuración de *resource
  server* y el DTO de paginación.
- **Decisión:** cada servicio tiene su propia copia (paquetes `exception`, `security`, `dto.PageResponse`). Así
  cada microservicio se construye, versiona y despliega de forma independiente.
- **Descartado:** un módulo Maven compartido, que acoplaría los ciclos de *release* de los dos servicios.

### D-23. Protección del endpoint interno
- **Contexto:** `DELETE /api/internal/users/{userId}/data` solo debe usarse desde la red interna.
- **Decisión:** doble barrera: wod-service exige un token con rol `ADMIN` (user-service reenvía el del
  administrador que elimina al usuario) y Nginx responde `404` a cualquier `/api/internal/**` que llegue desde
  fuera (Fase 5). El endpoint es idempotente.
- **Descartado:** un secreto de servicio a servicio adicional, innecesario al reutilizar el JWT del administrador.

### D-24. Qué listados se paginan
- **Contexto:** se piden "listados paginados", pero algunas respuestas alimentan gráficas o son catálogos pequeños.
- **Decisión:** se paginan los listados que crecen sin límite y se recorren por páginas: usuarios
  (`/api/admin/users`), WODs (`/api/wods`), histórico de resultados (`/api/results/me`) y propuestas para el
  administrador (`/api/admin/proposals`). Devuelven una lista completa los catálogos acotados (`/api/benchmarks`,
  `/api/exercises`), las series que se dibujan enteras (`/api/benchmarks/{id}/results/me`,
  `/api/personal-records/me`, ambas en orden cronológico ascendente), el WOD de hoy y "mis propuestas".
- **Descartado:** paginar las series de las gráficas, lo que obligaría al frontend a pedir todas las páginas.

### D-25. Benchmarks y su mejor marca
- **Contexto:** hay que mostrar "la mejor marca propia" de cada benchmark sin un campo que la guarde.
- **Decisión:** un atleta puede registrar el mismo benchmark tantas veces como quiera. La mejor marca se calcula al
  vuelo con la puntuación de `ResultFormat` (menos tiempo en `FOR_TIME`, más rondas/repeticiones en `AMRAP` y
  `EMOM`); en caso de empate gana la más antigua y el peso del sufijo ` @ Nkg` no interviene. Cada resultado se
  devuelve con su `score` numérico para la gráfica. El nombre de un benchmark es único sin distinguir mayúsculas
  (`409`) y, como en los WODs, su tipo no puede cambiar si ya tiene resultados.
- **Descartado:** guardar la mejor marca desnormalizada, que habría que mantener al borrar resultados.

### D-26. Récords personales
- **Contexto:** la tabla `personal_records` guarda levantamientos (`exercise`, `weight`), no "un récord por
  ejercicio".
- **Decisión:** cada fila es una marca registrada en una fecha; el récord (PR) de un ejercicio es la de mayor peso
  (empate: la más antigua), y `GET /api/personal-records/me/best` devuelve una por ejercicio en el orden de
  `ExerciseType`. Peso entre 0,01 y 999,99 kg con dos decimales como máximo (encaja en `NUMERIC(6,2)`); se devuelve
  siempre con dos decimales.
- **Descartado:** actualizar una única fila por ejercicio, que impediría dibujar la evolución (RF-09).

### D-27. Revisión de propuestas
- **Contexto:** aprobar una propuesta debe crear un WOD en la misma transacción; dos administradores podrían
  revisarla a la vez.
- **Decisión:** la propuesta se lee con bloqueo pesimista (`SELECT ... FOR UPDATE`), se comprueba que esté
  `PENDING` (si no, `409`), se crea el WOD aprobado con su nombre, descripción y tipo para la fecha indicada (o hoy
  en `APP_TIMEZONE` si el cuerpo falta o no trae `date`) y se marca `APPROVED`. La respuesta incluye la propuesta y el
  WOD creado. El modelo de datos de la especificación no relaciona propuesta y WOD, así que ese vínculo no se guarda. Al eliminar un
  usuario se borran sus propuestas, pero los WODs nacidos de ellas se conservan porque ya forman parte de la
  programación del box.
- **Descartado:** bloqueo optimista con `@Version`, que exigiría una columna fuera del modelo.

### D-28. Estadísticas
- **Contexto:** "totales, actividad de los últimos 30 días por semana, último resultado" sin más detalle.
- **Decisión:** `totals` cuenta resultados de WOD, resultados de benchmark y marcas registradas. La ventana son los
  30 días que terminan hoy (incluido), agrupados en semanas de lunes a domingo (convención española); cada semana
  cuenta por separado WODs, benchmarks y PRs según su fecha de registro (`created_at`). La primera semana puede
  empezar antes de la ventana y solo cuenta lo que cae dentro. `lastResult` es el resultado de WOD o de benchmark más
  reciente.
- **Descartado:** semanas naturales de domingo a sábado o contar por la fecha del WOD.

### D-29. Datos del perfil `demo` en wod-service
- **Contexto:** el perfil debe cargar WODs (uno con la fecha de hoy) y resultados y PRs del usuario de prueba, y
  la demo debe seguir teniendo "WOD del día" aunque se arranque otro día.
- **Decisión:** `DemoDataInitializer` crea en cada arranque un WOD aprobado para hoy si no existe ninguno (rota
  entre tres plantillas For Time/AMRAP/EMOM). La primera vez, mientras el atleta `DEMO_USER_ID` no tenga datos,
  carga además 11 WODs de las últimas cuatro semanas con su resultado, un borrador no aprobado para mañana, 9
  resultados de benchmarks (Fran, Cindy, Grace, Helen) con progresión, 15 marcas de 7 ejercicios y dos propuestas
  (una pendiente y otra rechazada). Las fechas son relativas al día de arranque, para que todo caiga dentro de la
  ventana de estadísticas.
- **Descartado:** una migración Flyway con datos de demo, que no podría usar fechas relativas ni activarse por
  perfil.

## Frontend

### D-30. Sesión en el navegador
- **Contexto:** la especificación pide guardar token y usuario en `localStorage` y cerrar la sesión al expirar.
- **Decisión:** el store `auth` guarda `{token, user}` en `localStorage` (`wodtracker.session`), lee `exp` del JWT
  (sin verificar la firma, que verifica siempre el backend) y programa un temporizador que cierra la sesión al
  caducar. Una respuesta `401` de cualquier llamada protegida también la cierra (los `401` del propio login no).
  Al terminar la sesión, `main.js` lleva al login; si fue por caducidad, se muestra el aviso "Tu sesión ha caducado"
  y tras volver a entrar se regresa a la página en la que estaba el usuario (solo rutas internas: `safeRedirect`).
  El riesgo de XSS propio de `localStorage` se acota no usando nunca `v-html` ni HTML de la API.
- **Descartado:** cookie `HttpOnly`, que exigiría cambiar el contrato del backend (cabecera `Bearer`) y añadir
  protección CSRF.

### D-31. Formularios y errores
- **Contexto:** validación en frontend y backend, con errores legibles por campo.
- **Decisión:** `utils/validation.js` y `utils/resultFormat.js` reproducen las reglas de los DTOs y de
  `ResultFormat`, de modo que la mayoría de errores se detectan antes de enviar. El cliente Axios convierte cada
  `ProblemDetail` en un `ApiError` con `message` (el `detail` del servidor) y `fieldErrors` (la propiedad `errors`),
  que los formularios muestran junto a cada campo; el resto de errores se muestran en un toast. El formulario de
  resultado no pide el texto canónico al atleta: tiene campos según el tipo (minutos y segundos; rondas y
  repeticiones; rondas) y un peso opcional, construye el texto (`04:05 @ 40kg`) y muestra cómo se guardará.
- **Descartado:** un campo de texto libre para el resultado.

### D-32. Fechas en el navegador
- **Contexto:** la API envía fechas (`2026-03-21`) y fechas-hora locales del box (`2026-03-21T19:30:00`).
- **Decisión:** se formatean con `Intl` en `es-ES` como valores de reloj de pared (zona UTC en el formateador), sin
  desplazarlas con la zona horaria del navegador. "Hoy" en la interfaz (cabecera del WOD del día, bloqueo de
  resultados de WODs futuros, fecha por defecto de los formularios) usa la fecha local del navegador; el servidor
  sigue siendo quien decide con `APP_TIMEZONE`.
- **Descartado:** una librería de fechas, innecesaria para este uso.

### D-33. Gráficas
- **Contexto:** gráficas de evolución (benchmarks y PRs) y de actividad semanal con Chart.js.
- **Decisión:** las series usan una paleta categórica validada para daltonismo (azul `#257de0`, naranja `#f47230`,
  aqua `#00b894`), líneas de 2 px, marcadores con anillo blanco, columnas de 24 px como máximo con separación de
  2 px entre segmentos apilados y rejilla gris de 1 px. Como el naranja y el aqua no alcanzan un contraste de 3:1
  sobre blanco, la gráfica de actividad lleva leyenda y, debajo, una tabla con los mismos datos; las de evolución
  van acompañadas del histórico en tabla. En `FOR_TIME` el eje Y trabaja en segundos pero muestra `mm:ss`, y su
  título indica "menos es mejor". La gráfica de evolución pide al menos dos puntos. Chart.js solo se registra con
  las piezas usadas y viaja en un *chunk* aparte que cargan únicamente las vistas con gráficas (todas las vistas,
  salvo el login y el WOD del día, se cargan bajo demanda).
- **Descartado:** invertir el eje Y en `FOR_TIME`, que confunde al leer los valores.

### D-34. Cronómetro
- **Contexto:** modos For Time, AMRAP y EMOM con cuenta atrás inicial de 10 s y aviso sonoro/visual.
- **Decisión:** `useTimer` mide con marcas de tiempo (no contando *ticks*), así que pausar, reanudar o un *tick*
  lento no acumulan error. For Time cuenta hacia arriba hasta pulsar "Terminar"; AMRAP es una cuenta atrás de N
  minutos; EMOM son N intervalos de un minuto con contador de rondas. Suena un pitido en los tres últimos segundos de
  la cuenta atrás, al empezar, en cada nuevo minuto del EMOM (con un destello de la tarjeta) y al terminar. El sonido
  usa la Web Audio API, se puede desactivar y no requiere ficheros de audio.
- **Descartado:** `setInterval` acumulando segundos, que deriva con la pestaña en segundo plano.

### D-35. Autor de las propuestas
- **Contexto:** la vista de propuestas del administrador debe mostrar el nombre del autor "cruzando con la lista de
  usuarios", pero wod-service solo conoce el `userId`.
- **Decisión:** la vista pide a user-service todos los usuarios recorriendo sus páginas (`/api/admin/users`, 100 por
  página) y muestra el nombre; si un autor ya no existe o la lista no se puede cargar, muestra "Usuario #id".
- **Descartado:** duplicar el nombre del autor en `wod_proposals` (no está en el modelo y quedaría desactualizado).

## Contenedores y CI/CD

### D-36. Imágenes Docker
- **Contexto:** Dockerfiles *multi-stage* con usuario no root y `HEALTHCHECK` contra `/actuator/health`.
- **Decisión:** los servicios se compilan con `maven:3.9-eclipse-temurin-17` (caché de `~/.m2` con BuildKit y capa
  de dependencias separada del código) y se ejecutan con `eclipse-temurin:17-jre` como el usuario de sistema
  `wodtracker`, con `-XX:MaxRAMPercentage=75` para respetar el límite de memoria del contenedor. Los tests no se
  ejecutan al construir la imagen: los ejecuta el CI antes de publicarla. El `HEALTHCHECK` usa `curl` (se instala
  solo si la imagen base no lo trae) y un `start-period` de 90 s para no marcar como fallido un arranque lento con
  Flyway. El frontend se construye con `node:22-alpine` y se sirve con `nginx:alpine` en el puerto 8080; las URL de
  los servicios se inyectan en la plantilla de Nginx al arrancar (`USER_SERVICE_URL`, `WOD_SERVICE_URL`) y la
  imagen expone `/healthz` para su propio *healthcheck*.
- **Descartado:** extraer el jar por capas (`jarmode=tools`), que complica la imagen sin un beneficio apreciable a
  este tamaño.

### D-37. Nginx como único punto de entrada
- **Contexto:** el navegador solo debe hablar con un origen y `/api/internal/**` no debe ser accesible desde fuera.
- **Decisión:** `location` por prefijo (gana el más largo): `/api/internal` y `/api/internal/` devuelven `404`;
  `/api/auth/`, `/api/users/` y `/api/admin/users[/]` van a user-service y el resto de `/api/` a wod-service. Nginx
  normaliza la URI (`%XX`, `//`, `.`, `..`) antes de elegir la `location`, así que las variantes codificadas también
  se bloquean. Los recursos con *hash* de `/assets/` se sirven con caché de un año e `immutable`, e `index.html` sin
  caché, con *fallback* de la SPA (`try_files ... /index.html`). Se añaden cabeceras de seguridad
  (`X-Content-Type-Options`, `X-Frame-Options`, `Referrer-Policy`, `Permissions-Policy`) en un fichero incluido en
  cada bloque, porque un `add_header` dentro de una `location` anula los heredados. Las bases de datos y los
  microservicios no publican puertos en el host; solo el frontend, Adminer y Mailpit.
- **Descartado:** exponer los puertos 8081/8082 en el host (dejaría la API interna accesible).

### D-38. Smoke test
- **Contexto:** `scripts/smoke-test.sh` debe recorrer el flujo principal con `curl` y `jq`.
- **Decisión:** lee `ADMIN_EMAIL`, `ADMIN_PASSWORD` y `APP_TIMEZONE` del entorno o de `.env` **sin** hacer `source`
  (valores como `DEMO_USER_NAME=Atleta Demo` se ejecutarían como órdenes), crea datos con un sufijo único para
  poder repetirse, comprueba además que `/api/internal` da `404` desde fuera y que un atleta no puede aprobar
  propuestas, y borra los WODs que ha creado aunque falle a mitad (`trap ... EXIT`). Para demostrar que los datos de
  un usuario eliminado desaparecen usa su propio token, que sigue siendo válido hasta caducar: sus listados
  devuelven vacío, `/api/users/me` responde `404` y su login `401`.
- **Descartado:** consultar directamente las bases de datos, que acoplaría el test a la infraestructura.

### D-39. Pipelines de GitHub Actions
- **Contexto:** CI en *push* y *pull request*, publicación de imágenes "tras CI en verde" y Sonar solo si hay
  secretos.
- **Decisión:** `ci.yml` (ramas distintas de `main`, *pull requests* y `workflow_call`) ejecuta en paralelo
  `mvnw verify` de cada servicio (que incluye `jacoco:check` ≥ 70 %) y `npm ci`, `lint`, `format:check`,
  `test --coverage` y `build` del frontend, con caché de Maven y npm y los informes de cobertura como artefactos.
  `docker-publish.yml` (*push* a `main` y etiquetas `v*`) llama a `ci.yml` como *workflow* reutilizable y solo si
  termina bien construye y publica las tres imágenes en GHCR con `docker/build-push-action` (etiquetas `latest` en
  `main`, SHA corto y versión de la etiqueta), usando `GITHUB_TOKEN` con `packages: write`. Así cada commit pasa el
  CI una sola vez. El análisis de SonarQube se ejecuta solo si existen `SONAR_TOKEN` y `SONAR_HOST_URL`, con
  `sonar.qualitygate.wait=true` para que un *quality gate* fallido rompa el pipeline; el plugin de Maven se invoca
  con sus coordenadas completas y versión fijada en el `pom.xml`.
- **Descartado:** `workflow_run`, que no permite saber con fiabilidad qué commit validó el CI en los *tags*.

### D-40. Swagger UI detrás de Nginx
- **Contexto:** Swagger UI debe ser accesible en ambos servicios, pero con Docker los servicios no publican puertos
  (D-37).
- **Decisión:** Nginx publica solo las rutas de documentación de cada servicio bajo `/swagger/user-service/` y
  `/swagger/wod-service/` (`swagger-ui.html`, `swagger-ui/**`, `v3/api-docs**`), quitando el prefijo y enviándolo en
  `X-Forwarded-Prefix`; los servicios usan `server.forward-headers-strategy=framework` para que springdoc genere sus
  URLs con ese prefijo. El documento OpenAPI declara `/` como servidor, de modo que "Try it out" llama a `/api` en el
  mismo origen y pasa por el enrutado normal de Nginx (incluido el bloqueo de `/api/internal`). Nginx elimina
  cualquier `X-Forwarded-Prefix` enviado por el cliente y fija `X-Forwarded-Host` (con el puerto, D-46), así que los
  servicios solo confían en cabeceras que pone el propio *proxy*.
- **Descartado:** publicar los puertos 8081/8082 en el host o un contenedor aparte de Swagger UI.

### D-41. Prueba de extremo a extremo en CI
- **Contexto:** los tests de cada módulo no prueban la pila completa. Faltaba comprobar que los contenedores
  arrancan juntos, el enrutado de Nginx, el email de bienvenida y Swagger UI tras el prefijo. Antes solo se podía
  comprobar a mano con Docker.
- **Decisión:** `ci.yml` tiene un job `e2e` que se ejecuta tras los tests de los servicios y del frontend:
  - copia `.env.example` a `.env`: valores de desarrollo, válidos en un *runner* efímero;
  - construye las imágenes con `docker-compose.dev.yml` y arranca la pila con `docker compose up --build --wait`,
    que espera a que los 7 contenedores estén sanos (falla si alguno no lo está en 5 minutos);
  - ejecuta `scripts/smoke-test.sh` y comprueba Swagger UI de ambos servicios a través de Nginx y Adminer;
  - si algo falla, vuelca `docker compose ps` y los logs.

  Como `docker-publish.yml` llama a `ci.yml`, las imágenes solo se publican si también pasa el `e2e`. El smoke test
  comprueba el email de bienvenida solo si se define `MAILPIT_URL`, para que siga funcionando contra el servidor de
  Vite sin Mailpit. Lo comprueba por la API de Mailpit: busca el mensaje dirigido al atleta recién registrado y
  repite la consulta unos segundos, porque el envío es asíncrono.
- **Descartado:** reutilizar en la publicación las imágenes construidas en el `e2e`, porque obligaría a pasarlas
  entre jobs como artefactos; la publicación las vuelve a construir con la caché de GitHub Actions. También se
  descartó un framework de pruebas de navegador (Playwright), que se añadió después (D-48).

### D-42. Endurecimiento de Nginx
- **Contexto:** el login y el registro no tenían límite de intentos, y Nginx no enviaba `Content-Security-Policy`
  ni `Strict-Transport-Security`.
- **Decisión:**
  - **Límite de peticiones:** `limit_req` limita `/api/auth/**` a 10 peticiones por minuto y por IP, con ráfagas de
    hasta 20 sin espera. Las ráfagas permiten que varios atletas del mismo box, tras una misma IP, entren a la vez.
    Por encima del límite Nginx responde `429` con un `ProblemDetail` en español y `Retry-After: 60`, que el
    frontend muestra como cualquier otro error; si llegase otro cuerpo, el cliente usa su propio mensaje para el
    `429`.
  - **CSP:** la SPA no tiene *scripts* ni estilos en línea, ni `eval`, ni recursos externos. Chart.js y Vue cambian
    estilos por el CSSOM, que la CSP no bloquea. Por eso su política solo admite el propio origen (`'self'`). Swagger
    UI incluye un `<style>` en su logo SVG, así que sus rutas admiten además estilos en línea, nunca *scripts* en
    línea. La política se guarda en la variable `$csp`, que se fija en el bloque `server` y se cambia en las
    `location` de Swagger, con un único `add_header` en el fichero de cabeceras. Si Swagger UI se sirve desde un
    dominio público, la CSP bloquea además la insignia del validador externo, que enviaría la URL del documento a
    swagger.io.
  - **HSTS:** solo se envía si la petición llegó por HTTPS (`$scheme` o `X-Forwarded-Proto` de un *proxy* TLS
    delante). Por HTTP los navegadores lo ignoran, y enviarlo podría forzar HTTPS en `localhost`. No lleva
    `includeSubDomains` porque no se conoce el dominio de despliegue.
  - **Verificación:** antes de cambiar Nginx se cargaron la SPA y Swagger UI en Chrome sin interfaz, servidas con la
    política propuesta. El job `e2e` lo repite contra Nginx: comprueba que la página se renderiza y que Chrome no
    registra ninguna violación de la CSP. También comprueba las cabeceras y que el login acaba respondiendo `429`.
- **Descartado:**
  - una única política con `'unsafe-inline'` para todo, que debilitaría la SPA por un logo;
  - el *hash* del estilo de Swagger UI, que cambia con cada versión;
  - limitar todas las rutas de `/api`, que no sufren fuerza bruta y pueden tener ráfagas legítimas (gráficas,
    paginación).
- **Limitación conocida:** con Docker Desktop, y en Linux para las conexiones a `localhost`, Docker puede hacer que
  todas las conexiones lleguen a Nginx desde la misma IP de su red. En ese caso el límite es común a todos los
  usuarios. Detrás de un *proxy* real habría que tomar la IP del cliente de su cabecera (`real_ip`).

### D-43. Dependabot
- **Contexto:** las dependencias de Maven y npm y las acciones de GitHub se actualizaban a mano. La última
  actualización de las acciones se hizo cuando GitHub avisó de que Node 20 estaba obsoleto.
- **Decisión:**
  - `.github/dependabot.yml` revisa cada lunes Maven (`user-service` y `wod-service`), npm (`frontend`) y GitHub
    Actions;
  - agrupa las versiones menores y los parches en una *pull request* por ecosistema, y deja las mayores en
    *pull requests* sueltas;
  - ignora las versiones mayores de Spring Boot y de springdoc: Spring Boot 4 es una migración en sí misma
    ([`lineas-futuras.md`](lineas-futuras.md));
  - usa mensajes de Conventional Commits (`build(deps)` y `ci(deps)`).

  Cada *pull request* pasa por `ci.yml`, incluido el `e2e`. `ci.yml` ya no se ejecuta por *push* en las ramas
  `dependabot/**`, para no repetir el pipeline que ya lanza la *pull request*.
- **Descartado:** vigilar las imágenes base de Docker. Usan etiquetas de una versión mayor fija
  (`eclipse-temurin:17-jre`, `node:22-alpine`, `postgres:16-alpine`) que ya se actualizan solas en cada
  construcción. Dependabot solo propondría versiones mayores, que aquí son decisiones deliberadas: Java 17 lo pide la
  especificación y PostgreSQL cambia el formato de los datos.

### D-44. Aviso de «¡Nuevo PR!» y calculadora de porcentajes
- **Contexto:** las mejores marcas ya existían (`/personal-records/me/best` y `myBest` de cada benchmark), pero la
  aplicación no avisaba al superarlas ni ayudaba a calcular cargas a partir del 1RM.
- **Decisión:**
  - **Aviso de nuevo PR:**
    - El frontend compara la marca nueva con la mejor que ya tenía cargada: la mejor marca por ejercicio en
      «Récords» y `myBest` en el benchmark.
    - En los benchmarks usa la misma regla que `ScoreKind.isBetter`, replicada en `isBetterScore` de
      `resultFormat.js`: menos tiempo en `FOR_TIME` y más rondas en `AMRAP` y `EMOM`.
    - Un empate no es PR, como en la API, que conserva la marca más antigua como la mejor.
    - La primera marca de un ejercicio o benchmark se anuncia como «Primera marca» y no como PR, porque no supera nada.
    - El aviso es un *toast* propio (tipo `record`, ámbar, con 🏆), que dura el doble que uno normal.
  - **Calculadora:**
    - Está en la vista de récords y comparte con ella el ejercicio seleccionado.
    - Toma como 1RM la mejor marca y la sigue cuando se registra un PR, pero se puede editar para planificar con otro
      valor.
    - Muestra del 50 al 100 % de 5 en 5, y acepta además un porcentaje entre el 1 y el 150 %.
    - Redondea al múltiplo más cercano de 2,5 kg por defecto, porque es la pareja de discos de 1,25 kg que tiene
      cualquier box. También admite 1 kg o dejar las cargas sin redondear.
- **Descartado:**
  - Que la API devolviese un indicador de PR al crear la marca. Cambiaría las respuestas de dos endpoints para un dato
    que el cliente ya puede calcular, y la comprobación seguiría haciéndose sobre las mismas mejores marcas.
  - Estimar el 1RM a partir de repeticiones (Epley, Brzycki), que depende de fórmulas discutibles y de datos que la
    aplicación no guarda (repeticiones por serie).

### D-45. PWA: cronómetro sin conexión y pantalla siempre encendida
- **Contexto:** el cronómetro se usa con el móvil en el suelo del box. La pantalla se apagaba durante el WOD y, sin
  cobertura, la aplicación no cargaba.
- **Decisión:**
  - **Instalable:** `manifest.webmanifest` con iconos de 192 y 512 px, uno *maskable* y otro para iOS, y un acceso
    directo al cronómetro. Los PNG se generaron con Chrome sin interfaz a partir de `favicon.svg`. Nginx sirve el
    manifiesto con `application/manifest+json`, porque el `mime.types` de serie puede no tenerlo.
  - **Service worker propio:** `build/serviceWorkerPlugin.js` es un plugin de Vite que, en el *build*, genera
    `/sw.js` a partir de `build/service-worker.js`. Le añade la lista de todos los ficheros del *bundle* y de
    `public/`, y una versión que es el *hash* de todos ellos.
    - Al instalarse precarga toda la SPA, incluidas las vistas que se cargan bajo demanda.
    - Las páginas se piden primero a la red. Si falla o tarda más de 4 s (cobertura débil), se sirve la SPA de la
      caché.
    - Los estáticos salen de la caché; `/api` y `/swagger` van siempre a la red.
    - Al activarse borra las cachés de versiones anteriores. Solo se registra en producción, porque en desarrollo
      Vite sirve módulos que no deben cachearse.
    - `/sw.js` pasa por la `location /` de Nginx, con `Cache-Control: no-cache`, para que una nueva versión se
      detecte enseguida.
  - **Pantalla encendida:** `useWakeLock` pide un *wake lock* de pantalla desde la cuenta atrás hasta que el WOD
    termina o se reinicia el cronómetro, pausas incluidas. El navegador lo suelta al ocultar la página, así que se
    vuelve a pedir al volver a verla. Si el navegador no lo admite o lo deniega, la vista lo indica.
  - **Sin conexión:** la aplicación muestra un aviso: el cronómetro funciona, pero para consultar o guardar datos
    hace falta conexión.
  - **Verificación:** hay tests del *service worker* que ejecutan la plantilla real con `caches` y `fetch` falsos.
    Además, `scripts/pwa-offline-check.mjs` maneja Chrome por el protocolo de DevTools en dos fases. Primero inicia
    sesión con la pila levantada y espera a que el *service worker* cachee la SPA. Después, con el frontend parado,
    abre el cronómetro desde la caché y comprueba que la cuenta atrás avanza. El job `e2e` ejecuta ambas fases.
- **Descartado:**
  - `vite-plugin-pwa` (Workbox): añade dependencias y configuración para algo que aquí cabe en unas 60 líneas.
  - Guardar en caché las respuestas de la API para consultarlas sin conexión: mostraría datos viejos sin avisar, y
    registrar resultados sin conexión exigiría una cola de sincronización.
  - Hacer público el cronómetro para usarlo sin sesión: obligaría a cambiar el router, el *guard* y el *layout*.
    Sin conexión, el cronómetro funciona mientras dure la sesión (`JWT_EXPIRATION_MINUTES`, 8 h por defecto).
- **Limitación:** el *service worker* y el *wake lock* exigen un contexto seguro (`localhost` o HTTPS). Desde otro
  dispositivo de la red por HTTP la aplicación funciona con conexión, pero no se instala ni funciona sin ella.

### D-46. Cabecera `Host` con puerto en el *proxy*
- **Contexto:** al añadir la prueba de la PWA, el primer login real desde Chrome contra la pila Docker recibió un
  `403`. El fallo existía desde la fase 5:
  - Nginx reenviaba `Host` y `X-Forwarded-Host` como `$host`, que quita el puerto.
  - El navegador envía `Origin: http://localhost:8080` en cada escritura (POST, PUT y DELETE).
  - Los servicios calculaban como origen propio `http://localhost`, es decir, el puerto 80.
  - Spring trataba la petición como de otro origen (CORS) y la rechazaba, porque solo admite `http://localhost:5173`.

  Desde el navegador no se podía iniciar sesión ni guardar nada a través de Nginx. No se había detectado porque el
  smoke test usa `curl`, que no envía `Origin`, y las comprobaciones manuales se hicieron con el *proxy* de Vite,
  donde el origen es `5173`.
- **Decisión:**
  - Nginx reenvía el `Host` que usó el navegador, con su puerto (`$http_host`). Si la petición llega sin `Host`, usa
    `$host`. Así el origen que calculan los servicios coincide con el `Origin` del navegador, sea cual sea el
    puerto publicado (`FRONTEND_PORT`) o el dominio.
  - Para que no vuelva a pasar:
    - un test de integración en cada servicio reproduce una escritura del navegador tras Nginx, y comprueba que
      con el puerto pasa y sin él da `403`;
    - el smoke test envía `Origin` en sus escrituras;
    - el job `e2e` inicia sesión con Chrome en la prueba de la PWA.
- **Descartado:** añadir `http://localhost:8080` a los orígenes CORS permitidos. Dependería del puerto publicado y
  del dominio de despliegue, y trataría como petición de otro origen la que en realidad es del mismo.

### D-47. HTTPS opcional con Caddy
- **Contexto:** instalar la aplicación, usar el cronómetro sin conexión y mantener la pantalla encendida (D-45)
  exigen HTTPS fuera de `localhost`. La pila solo servía HTTP, así que en los móviles del box, que es justo donde se
  usan, esas funciones no estaban disponibles.
- **Decisión:**
  - `docker-compose.https.yml` añade Caddy delante de Nginx; los servicios no cambian.
  - Una sola variable elige el certificado: `CADDY_TLS=internal` usa la CA propia de Caddy, pensada para la red local
    con la IP del ordenador como `SITE_ADDRESS`, y un email usa Let's Encrypt con un dominio público.
  - Caddy escucha en los mismos puertos que publica (`HTTP_PORT`, `HTTPS_PORT`). El puerto HTTPS va en la dirección
    del sitio y no en la opción `https_port`: Caddy entiende `https_port` como el puerto al que los clientes llegan
    como el 443 estándar, y lo quitaría de la redirección desde HTTP. No usa HTTP/3, que necesitaría publicar también
    el puerto UDP.
  - Caddy conserva el `Host` del navegador y envía `X-Forwarded-Proto: https`. Nginx ahora reenvía ese esquema a los
    servicios (`$forwarded_proto`) en lugar del suyo (`http`). Sin ello, el origen que calculan los servicios
    (`http://…`) no coincidiría con el `Origin` del navegador (`https://…`), y las escrituras volverían a recibir
    `403` (D-46). El mismo valor decide cuándo se envía HSTS (D-42). Nginx solo acepta `https` de esa cabecera.
  - El job `e2e` arranca Caddy con su CA interna y comprueba cuatro cosas: el certificado, confiando en la raíz como
    haría un móvil; HSTS; la redirección desde HTTP, y un login con `Origin: https://…`. Los tests de integración
    de los servicios cubren el mismo caso.
- **Descartado:**
  - Certificados en Nginx, que obligarían a gestionarlos y renovarlos a mano.
  - Traefik, que requiere más configuración para el mismo resultado.
  - Confiar en el `X-Forwarded-For` de Caddy para el límite de intentos. Mientras el puerto 8080 de Nginx siga
    publicado, cualquier cliente podría falsearlo para saltarse el límite, así que, detrás de Caddy, el límite es
    común a todos los usuarios (D-42).

### D-48. Pruebas de la interfaz con Playwright
- **Contexto:** el fallo de D-46 demostró que una prueba de la API con `curl` no detecta lo que solo ocurre en el
  navegador. Aun después de corregirlo, el `e2e` solo usaba Chrome para iniciar sesión y abrir el cronómetro. El
  resto de pantallas solo se probaban con Vitest contra una API simulada, que no detecta si el frontend espera algo
  distinto de lo que la API devuelve realmente.
- **Decisión:** `@playwright/test` con dos tests en `frontend/e2e/`, cada uno con pasos (`test.step`):
  - **el día de un atleta:** registro, resultado del WOD de hoy, historial, récords con el aviso «¡Nuevo PR!» y la
    calculadora, un benchmark y una propuesta;
  - **el administrador:** aprueba una propuesta, crea un WOD y da de baja a un atleta con todos sus datos.

  Los datos de cada ejecución llevan un sufijo único y se borran al terminar, así que se pueden repetir contra la
  misma pila. Las preparaciones y la limpieza usan la API; lo que se comprueba, la interfaz. Los localizadores son
  accesibles: etiqueta, rol y texto. Usan el Chrome del sistema (`channel: 'chrome'`), así que no descargan
  navegadores. Se ejecutan de uno en uno, porque Nginx limita los logins por IP. El job `e2e` los ejecuta contra
  Nginx y, si fallan, sube como artefacto el informe con capturas y trazas. En local se pueden lanzar contra el
  servidor de Vite con los dos servicios en marcha.
- **Descartado:** ampliar el script del protocolo de DevTools de la PWA, que no está pensado para recorrer
  formularios. También se descartó un test por pantalla, que multiplicaría los logins contra el límite y el tiempo
  del job.

### D-49. Nombre visible: crossfit
- **Contexto:** la aplicación se presentaba como *WODTracker*, pero el producto se llama *crossfit*, como el
  repositorio.
- **Decisión:** *crossfit* es el nombre que ve el usuario: la cabecera de la interfaz, el título de la pestaña, el
  manifiesto de la PWA, el email de bienvenida y los títulos de Swagger UI. También se usa en la documentación, los
  comentarios y las descripciones de los módulos, y en el dominio de las cuentas de ejemplo y del remitente de los
  emails (`admin@crossfit.local`, `atleta@crossfit.local`, `no-reply@crossfit.local`). Una base de datos que ya
  tenga un administrador lo conserva con su email: solo se crea uno nuevo si no existe ninguno. Los identificadores
  técnicos siguen siendo `wodtracker`: paquetes Java, bases de datos, imágenes Docker, claves de `localStorage` y
  prefijo de la caché del service worker.
- **Descartado:** renombrar también esos identificadores. No los ve el usuario, y cambiarlos dejaría huérfanos los
  volúmenes de PostgreSQL y las imágenes ya publicadas, y cerraría las sesiones abiertas.

### D-50. Confirmación del email en el registro
- **Contexto:** el registro activaba la cuenta al momento y nadie comprobaba que el email fuera de quien se
  registraba: cualquiera podía crear una cuenta con una dirección ajena.
- **Decisión:** una cuenta registrada queda pendiente (`email_verified = false`, migración `V3`) hasta que se abre el
  enlace del email de bienvenida. Hasta entonces el login responde `403` con `code` `EMAIL_NOT_VERIFIED`, pero solo
  si la contraseña es correcta, para no revelar a un tercero si el email existe.
  - **Enlace:** el código son 32 bytes aleatorios en Base64URL. Solo viaja en el email; el servicio guarda su SHA-256
    y la caducidad (`VERIFICATION_EXPIRATION_HOURS`, 24 h por defecto). Sirve una vez, y un enlace nuevo invalida
    los anteriores. Los eventos ocultan el código en `toString()` para que no acabe en un log.
  - **Flujo:** el enlace (`APP_PUBLIC_URL/verify-email?token=…`) abre una página de la SPA que envía el código con
    `POST /api/auth/verify-email`. El reenvío (`POST /api/auth/resend-verification`) responde `202` exista o no la
    cuenta. Nginx limita ambos como el resto de `/api/auth/`.
  - **Sin confirmación:** las cuentas que crea un administrador (las avala él), el administrador inicial y el atleta
    de demostración. Las cuentas que ya existían quedan confirmadas al migrar.
  - **Interfaz:** tras registrarse, la SPA pide confirmar el email en lugar de abrir la sesión. El login sin confirmar
    ofrece reenviar el enlace, y la gestión de usuarios marca las cuentas pendientes.
  - **Pruebas:** el smoke test y Playwright leen el enlace en Mailpit. Sin Mailpit, el smoke test usa una cuenta
    creada por el administrador.
  - **URL pública:** `APP_PUBLIC_URL` se puede configurar, y con `docker-compose.https.yml` apunta por defecto a
    `https://SITE_ADDRESS:HTTPS_PORT`, para que el enlace funcione desde el móvil.
- **Descartado:** un `GET /api/auth/verify-email?token=` que confirmara al abrirlo: los antivirus y las vistas
  previas del correo abren los enlaces y lo consumirían. También iniciar sesión directamente al confirmar, que
  convertiría el enlace en una llave de la cuenta mientras no caduca. Y guardar el código en claro o en una tabla
  aparte: con una pendiente por cuenta bastan dos columnas.

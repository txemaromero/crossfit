# Líneas futuras

crossfit cumple los requisitos funcionales y no funcionales de la especificación. Para llegar a ellos con un
alcance razonable se tomaron decisiones deliberadamente sencillas, registradas en [`decisiones.md`](decisiones.md),
que son adecuadas para un box pequeño pero tienen límites conocidos. Este apartado describe una tarea de
mantenimiento previa a cualquier despliegue real, la migración a Spring Boot 4, y cuatro evoluciones que superan
esos límites:

- las dos primeras refuerzan el modelo de autenticación;
- la tercera mejora la consistencia entre los microservicios;
- la cuarta añade la funcionalidad social que más se echa en falta.

| Línea | Qué resuelve | Decisiones que revisa | Esfuerzo |
|---|---|---|---|
| 1. Tokens firmados con RS256 y clave pública en JWKS | Solo user-service puede emitir tokens | D-06, D-23 | Medio |
| 2. Token de acceso corto y *refresh token* en cookie `HttpOnly` | Revocación y cambios de rol en minutos; token fuera de `localStorage` | D-06, D-30, D-45 | Alto |
| 3. Borrado de usuarios con *outbox* y reintentos | Elimina la ventana de inconsistencia del borrado | D-11, D-23 | Alto |
| 4. Ranking por WOD y por benchmark | Comparar resultados entre los atletas del box | D-19, D-35 | Medio–alto |

El orden recomendado es el de la tabla:

- la línea 1 aporta la clave con la que se firma la credencial entre servicios de la línea 3;
- la línea 3 proporciona el mecanismo de eventos que necesita el ranking (línea 4);
- la línea 2 es independiente, pero es la que más cambia el contrato de la API.

Antes que todas ellas, cualquier despliegue real debe migrar a Spring Boot 4. No es una funcionalidad nueva, sino
mantenimiento, y se describe a continuación.

## Antes de un despliegue real: migración a Spring Boot 4

**Situación actual.** La especificación fija Spring Boot 3.5.x, y los dos servicios usan la 3.5.16. El soporte
gratuito de esa versión terminó el 30 de junio de 2026, y la 3.5.16 es su última versión gratuita. Desde entonces
solo hay soporte comercial (hasta 2032), así que el sistema no recibe parches de seguridad gratuitos del *framework*
ni de las dependencias cuyas versiones fija. Dependabot está configurado para no proponer el salto a la versión 4
(D-43), precisamente porque no es una actualización rutinaria.

**Propuesta.** Migrar a la última versión de Spring Boot 4 con soporte gratuito. La versión 4 sigue admitiendo
Java 17, así que la base del proyecto se mantiene, pero trae cambios incompatibles que hay que abordar en los dos
servicios:

- nuevas versiones mayores de Spring Framework y Spring Security, y el paso a Jakarta EE 11;
- Jackson 3, con otros paquetes, en lugar de Jackson 2;
- los *starters* y la autoconfiguración, divididos en módulos más pequeños, con algunos cambios de nombre;
- springdoc-openapi 3, la versión compatible con Spring Boot 4.

Para cada uno conviene seguir la guía de migración oficial. Se puede pasar primero por la última 3.5 y eliminar los
avisos de API obsoleta antes de dar el salto. Tras migrar hay que quitar de `.github/dependabot.yml` las exclusiones
de versiones mayores de Spring Boot y springdoc, para que las siguientes actualizaciones vuelvan a llegar solas.

**Impacto.** El código de negocio apenas cambia. Los cambios se concentran en la configuración de seguridad, la
serialización JSON, los tests de la capa web y las dependencias. La batería de tests y el job `e2e` permiten
comprobar que el comportamiento observable no cambia. Esfuerzo: medio.

## 1. Firma de los tokens con RS256 y publicación de la clave pública (JWKS)

**Situación actual.** user-service firma los JWT con HS256 y un secreto compartido, `JWT_SECRET`, que wod-service
también conoce para validarlos (D-06). Con una clave simétrica, quien puede validar un token también puede emitirlo:
si wod-service o su configuración quedaran comprometidos, un atacante podría fabricar tokens de administrador válidos
para todo el sistema.

**Propuesta.**

- user-service firma con una clave privada asimétrica (RS256, o ES256 con curvas elípticas) que solo él conoce.
  Publica la clave pública en formato JWKS en `/.well-known/jwks.json`, accesible solo desde la red interna.
- wod-service deja de recibir `JWT_SECRET` y valida los tokens con `NimbusJwtDecoder.withJwkSetUri(...)`, que
  descarga las claves y las guarda en caché.
- Cada token indica en su cabecera con qué clave se firmó (`kid`), lo que permite rotar las claves. La nueva se
  publica junto a la anterior hasta que caducan los tokens firmados con esta.
- Se añaden los *claims* `iss` y `aud`, que D-06 descartó por innecesarios con un único secreto compartido. Con
  ellos, cada servicio rechaza los tokens emitidos para otro destinatario.

**Impacto.** Los cambios se limitan a la configuración de seguridad de los dos servicios y a la gestión de la clave
privada, que pasa a ser el secreto de despliegue en lugar de `JWT_SECRET`. Ni el contrato de la API ni el frontend
cambian.

## 2. Token de acceso de corta duración con *refresh token* en cookie `HttpOnly`

**Situación actual.** El token de acceso dura 8 horas (`JWT_EXPIRATION_MINUTES=480`) y la SPA lo guarda en
`localStorage` (D-30). Esto tiene tres consecuencias:

- un cambio de rol o la baja de un usuario no surten efecto hasta que caduca su token (D-06). Un administrador al que
  se le retira el rol conserva sus permisos hasta 8 horas;
- un fallo de XSS podría leer el token. La CSP estricta de Nginx (D-42) reduce mucho ese riesgo, pero no lo elimina;
- no hay forma de cerrar desde el servidor la sesión de un usuario, por ejemplo tras el robo de un móvil.

**Propuesta.**

- **Token de acceso de 5 a 15 minutos**, que la SPA guarda solo en memoria.
- **Refresh token opaco y aleatorio**, en una cookie `HttpOnly`, `Secure` y `SameSite=Strict` restringida a la ruta
  `/api/auth/refresh`. user-service guarda solo su *hash*, con la fecha de caducidad y el dispositivo, en una tabla
  nueva (migración `V3`).
- **Rotación:** cada renovación entrega un refresh token nuevo e invalida el anterior. Si alguien reutiliza uno ya
  usado, se revoca toda su cadena, porque indica que lo han robado.
- **Revocación:** cerrar la sesión, cambiar la contraseña, cambiar el rol o dar de baja al usuario revocan sus
  refresh tokens. Cualquier cambio surte efecto, como mucho, al caducar el token de acceso, es decir, en minutos.
- **Frontend:** el interceptor de Axios renueva el token de acceso al recibir un `401` y repite la petición una
  sola vez.
- **Protección CSRF:** el navegador envía la cookie automáticamente, así que el endpoint de renovación debe
  protegerse. Bastan `SameSite=Strict` y la comprobación de la cabecera `Origin`.

**Impacto.**

- Cambia el contrato de autenticación: el login devuelve la cookie y un token corto, y se añaden
  `/api/auth/refresh` y `/api/auth/logout`. También cambian el store de sesión y el cliente HTTP del frontend.
- Exige HTTPS en producción, por la cookie `Secure`.
- Afecta a la PWA (D-45). Hoy el cronómetro funciona sin conexión mientras dura el token, 8 horas. Con tokens de
  minutos dejaría de hacerlo, así que conviene, a la vez, permitir usar el cronómetro sin sesión: no necesita datos
  del servidor.

## 3. Borrado de usuarios con *outbox* y reintentos

**Situación actual.** Al eliminar un usuario, user-service hace lo siguiente dentro de una transacción (D-11):

1. Borra la fila del usuario.
2. Llama de forma síncrona a wod-service para borrar sus datos de entrenamiento.
3. Si esa llamada falla, deshace el borrado.

Este diseño tiene dos límites:

- queda una ventana pequeña de inconsistencia: si la confirmación local falla después de que wod-service haya
  borrado los datos, el usuario seguiría existiendo sin ellos;
- la llamada reutiliza el JWT del administrador (D-23), así que el borrado depende de que ese token siga vigente y
  de que wod-service esté disponible en ese momento.

**Propuesta: el patrón *transactional outbox*.**

- En la misma transacción que borra el usuario, user-service inserta el evento «usuario eliminado» en una tabla
  `outbox`. Así el evento existe si, y solo si, el borrado se ha confirmado.
- Un proceso periódico entrega los eventos pendientes y los marca como entregados. Si falla, reintenta con esperas
  crecientes.
  - La entrega puede ser la llamada actual al endpoint interno, que ya es idempotente y admite reintentos.
  - Si aparecieran más consumidores, puede pasar a un *broker* de mensajes como RabbitMQ.
- La llamada se autentica con una credencial propia del servicio: un token con un rol `SERVICE`, firmado con la
  clave de la línea 1. Deja de usar el token del administrador.
- El borrado ya no depende de la disponibilidad de wod-service. El administrador recibe la confirmación en cuanto
  se confirma el borrado local, y la limpieza termina segundos después (consistencia eventual).

**Impacto.**

- Hace falta una tabla nueva, el proceso de entrega y una forma de detectar los eventos que no logran entregarse.
- La consistencia eventual debe reflejarse en la interfaz, con un mensaje como «los datos se borrarán en unos
  instantes».
- Como ya se razonó en D-11, solo compensa si crece el número de usuarios o de servicios que guardan datos de
  usuario. Su mayor valor es servir de base para propagar otros eventos entre servicios, como el cambio de nombre
  que necesita la línea 4.

## 4. Ranking por WOD y por benchmark

**Situación actual.** Cada atleta ve solo sus propios resultados, aunque comparar con los compañeros del box es una
parte central del CrossFit. Además, wod-service no conoce los nombres de los atletas: solo guarda su `userId`
(D-35).

**Propuesta.**

- **Endpoints** `GET /api/wods/{id}/leaderboard` y `GET /api/benchmarks/{id}/leaderboard`. Ordenan con la misma
  regla que ya usan las mejores marcas (`ScoreKind`): menos tiempo en *For Time* y más rondas y repeticiones en AMRAP
  y EMOM. Los empates se ordenan por fecha de registro. En los WODs cada atleta tiene un único resultado (D-19); en
  los benchmarks cuenta su mejor marca.
- **Nombres:** wod-service mantiene una copia local con el id, el nombre visible y si el atleta quiere aparecer en el
  ranking. La actualizan los eventos de user-service (alta, cambio de nombre y baja) mediante el *outbox* de la
  línea 3. La alternativa síncrona, un endpoint de nombres por id en user-service, es más sencilla pero haría que el
  ranking falle siempre que user-service no esté disponible.
- **Privacidad:** cada atleta decide si aparece en el ranking y con qué nombre. Por defecto no aparece: un resultado
  deportivo asociado a un nombre es un dato personal según el RGPD.
- **Comparación justa:** antes conviene distinguir los resultados Rx de los Scaled (con o sin escalar el
  entrenamiento). Sin esa distinción, el ranking compararía como iguales resultados que no lo son.

**Impacto.** Hacen falta consultas con índices por WOD y puntuación, la copia de nombres y su sincronización, y una
vista nueva en el frontend. Si se elige la vía de eventos, depende de la línea 3.

## Otras mejoras

Quedan otras mejoras de menor alcance que no cambian la arquitectura:

- recuperar la contraseña por email, aprovechando el servidor de correo que ya existe;
- marcar los resultados como Rx o Scaled;
- avisar al autor cuando se revisa su propuesta;
- métricas y trazas comunes a los dos servicios (Micrometer, Prometheus y un identificador de traza);
- exportar los datos personales, en virtud del derecho de acceso del RGPD;
- análisis de vulnerabilidades de las imágenes Docker en el CI.

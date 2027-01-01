<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="documentacion/marca/cineclick-logo-oscuro.svg">
    <img src="documentacion/marca/cineclick-logo-claro.svg" alt="CineClick" height="64">
  </picture>
</p>

# CineClick – Backend

Backend de CineClick, una app de venta de entradas de cine, para el TPO de Aplicaciones Interactivas: API REST con Spring Boot y base de datos SQL. El frontend (React) está en [Roman-lc/FrontCineClick](https://github.com/Roman-lc/FrontCineClick).

**[Abrir la demo](https://cineclick.rlc.com.ar)** · Si el servidor está apagado, tarda unos segundos en arrancar. La presentación, el recorrido y las capturas están en el [README del frontend](https://github.com/Roman-lc/FrontCineClick#readme).

**Equipo:** [Roman](https://github.com/Roman-lc), [Gianluca](https://github.com/malfattigianluca), [Lucas](https://github.com/LucasGagliani) y [Rodrigo](https://github.com/RodriNaco). El backend lo hicimos entre los cuatro desde una misma computadora. Por eso el autor que figura en los commits no refleja quién participó.

**Stack:** Java 21, Spring Boot 3.3 (Web, Data JPA, Validation), H2, Lombok, Maven y `spring-security-crypto` (solo para BCrypt).

## Requisitos

- **JDK 21.** Nada más: Maven lo baja el wrapper (`mvnw`) y la base de datos es H2 embebida, que se guarda en un archivo dentro del proyecto. No hace falta Docker ni instalar una base.

## Levantar desde cero

```bash
git clone https://github.com/Roman-lc/BackCineClick.git
cd BackCineClick
./mvnw spring-boot:run
```

En Windows con CMD es `mvnw.cmd spring-boot:run`. También se puede correr `CineClickApplication` desde IntelliJ (con la carpeta del proyecto como directorio de trabajo, para que la base quede en `data/`).

La API queda en `http://localhost:8080`. La primera vez que arranca con la base vacía siembra los datos de demo (tarda unos segundos); los arranques siguientes no los duplican.

## Configuración

Todo está en `src/main/resources/application.properties`. Cualquier valor se puede cambiar sin tocar el archivo con una variable de entorno (Spring la toma con mayúsculas y guiones bajos: `SERVER_PORT=8081`) o con un argumento (`./mvnw spring-boot:run -Dspring-boot.run.arguments=--server.port=8081`). El único secreto es la clave del servicio de mails, que es opcional y va en una variable de entorno.

| Propiedad | Por defecto | Qué hace |
|---|---|---|
| `server.port` | `8080` | Puerto de la API |
| `spring.profiles.default` | `demo` | Perfil con el seed de datos de demo. Los tests usan el perfil `test`, sin seed |
| `spring.datasource.url` | `jdbc:h2:file:./data/cineclick` | Base H2 en archivo, en `data/` |
| `spring.jpa.show-sql` | `false` | `true` muestra cada consulta SQL en la consola |
| `cineclick.demo.semilla` | `20261101` | Semilla del generador aleatorio del seed: misma semilla, mismos datos |
| `cineclick.funciones.minutos-limpieza` | `20` | Margen entre funciones de una sala |
| `cineclick.funciones.minutos-publicidad` | `15` | Publicidad antes de la película (para estimar el fin en la doble función) |
| `cineclick.combinables.margen-minutos` / `ventana-horas` | `10` / `3` | Doble función: margen mínimo entre una y otra y ventana de búsqueda |
| `cineclick.limite.pedidos-por-minuto` | `20` | Límite por IP de los formularios públicos (búsqueda de compra, arrepentimiento, soporte, recuperar contraseña) |
| `BREVO_API_KEY` y `MAIL_REMITENTE` (variables de entorno) | vacías | Activan los mails ([cómo configurarlos](CONFIGURAR_EMAIL.md)). Sin ellas no se envía nada |
| `cineclick.mail.maximo-por-dia` / `maximo-por-destino` | `200` / `5` | Tope diario de mails, en total y por casilla |
| `cineclick.ingreso.minutos-antes` / `minutos-despues` | `60` / `30` | Ventana de ingreso para validar entradas |
| `cineclick.frontend.url` (`CINECLICK_FRONTEND_URL`) | `http://localhost:5173` | Base del enlace `/restablecer?token=...` del correo de recuperación y de los demás enlaces |

## Datos de demo (seed)

Corre solo en el perfil `demo` (el de por defecto) y está en `config/`: `CatalogoDemo` (cines, salas, películas y cuentas), `ProgramadorDeFunciones` (horarios) y `GeneradorDeCompras` (compras y lo que depende de ellas).

- **Fechas relativas al día de arranque:** funciones desde hace 21 días hasta 7 días hacia adelante, compras de los últimos 21 días y estrenos ubicados respecto de hoy. La cartelera nunca queda vacía, se clone cuando se clone.
- **Determinístico:** usa un generador aleatorio con semilla fija (`cineclick.demo.semilla`), así todos obtienen los mismos datos.
- **Idempotente:** si la base ya tiene datos, no los duplica. En cada arranque completa las funciones que falten para cubrir los próximos 7 días.

Qué crea:

- **4 cines** (Abasto, Recoleta, Palermo y Núñez) con 4 a 6 salas: 2D tradicionales, una 3D, una Premium y, en algunos, IMAX o 4D; de 60 a 242 butacas, con pasillos.
- **17 películas** (en cartelera, en preventa y próximos estrenos) y **unas 460 funciones**: entre 50 y 60 por día desde hoy hasta dentro de una semana (tres salas por cine con el día completo, para que también haya variedad a la noche) y 1 por día en las tres semanas anteriores (para el historial). Los horarios siguen la grilla de una sala real: la primera entre las 12:30 y las 14:30 y la última a más tardar a las 23:30 (00:30 viernes y sábados); cada una empieza después del fin de la anterior (duración + 15 min de publicidad + 15 a 20 de limpieza), redondeado a múltiplos de 10. El formato coincide con la sala; más castellano en animación, más subtitulado a la noche; más funciones para los estrenos.
- **Unas 1.200 compras** con butacas únicas y totales calculados como en el backend: más a la noche y los fines de semana, de 1 a 6 entradas (más peso en 2), ~70 % General, ~15 % Menor (solo en películas ATP), ~15 % Jubilado; ~15 % con promoción; ~20 % vencidas o canceladas y ~2 % arrepentidas; en funciones pasadas, ~85 % de las entradas usadas. Hoy hay una función agotada y algunas "Casi llena", y entradas de hoy en cada cine para probar la validación.
- **8 promociones**, una por cada regla y estado (ver más abajo), con los contadores de uso de acuerdo con las compras.
- **5 consultas de soporte** (abiertas y resueltas) y una solicitud de arrepentimiento fuera de plazo pendiente de revisión.
- **1 administrador, 4 clientes de prueba y 60 clientes genéricos** (sin contraseña publicada) que generan el volumen para las métricas.

**Resetear la demo:** frenar el backend, borrar la carpeta `data/` y volver a arrancar. Se siembra todo de nuevo con las fechas del día.

La demo completa (cuentas de prueba, compras y promociones) solo se siembra sobre una base vacía. Si `data/` ya tenía datos de una versión anterior, el backend deja un aviso en el log y no crea las cuentas de prueba (que aparecerían sin compras): hay que resetear.

### Cuentas de prueba

| Cuenta | Email | Contraseña | Qué muestra |
|---|---|---|---|
| Administrador | `admin@cineclick.com` | `admin123` | Panel completo con métricas, compras, validación y promociones |
| Cliente frecuente | `ana@cineclick.com` | `ana123` | Compras próximas y anteriores, entradas usadas, una arrepentida y otra pendiente de revisión |
| Cliente con función hoy | `martin@cineclick.com` | `martin123` | Una función hoy a la noche |
| Cliente nuevo | `sofia@cineclick.com` | `sofia123` | Sin compras: puede usar `BIENVENIDA` |
| Cliente ocasional | `diego@cineclick.com` | `diego123` | Tres compras: una vista, una próxima y una vencida |

### Base de datos

H2 guardada en archivo (`data/cineclick.mv.db`): los datos no se pierden al reiniciar. Para ver las tablas desde el navegador:

- Está apagada por defecto: arrancar con la variable de entorno `H2_CONSOLE_ENABLED=true`
- URL: `http://localhost:8080/h2-console`
- JDBC URL: `jdbc:h2:file:./data/cineclick`
- Usuario `sa`, sin contraseña

Al arrancar, `MigracionDatos` actualiza bases de versiones anteriores (enums, vigencia de promociones, contraseñas en texto plano a BCrypt, salas sin plano) y deja en el log lo que cambió.

## Publicar la demo

El `Dockerfile` arma la imagen para la demo pública. A diferencia del uso local:

- La base es en memoria: cada arranque vuelve a crear los datos de ejemplo y borra lo que cargaron los visitantes.
- La consola de H2 está apagada.
- Manda emails solo si el hosting define `BREVO_API_KEY`, `MAIL_REMITENTE` y `CINECLICK_FRONTEND_URL` ([cómo configurarlos](CONFIGURAR_EMAIL.md)).
- El puerto sale de la variable `PORT` (por defecto, `8080`).

```bash
docker build -t cineclick-demo .
docker run -p 8080:8080 cineclick-demo
```

Con 1 CPU los datos están listos en unos 13 segundos; con 0,1 CPU, en unos dos minutos y medio.

## Estructura

```text
controller  → recibe los requests HTTP y devuelve JSON
service     → reglas de negocio
repository  → acceso a datos (Spring Data JPA, cumple el rol de DAO)
model       → entidades JPA
dto         → lo que entra y sale de la API
exception   → manejo de errores centralizado
config      → seed de demo, migraciones, control de admin (@SoloAdmin), BCrypt y reloj
```

El flujo es `Cliente → Controller → Service → Repository → Base de datos`. En `documentacion/` están los diagramas UML y `explicacion-del-proyecto.md`.

## Endpoints

🔒 = solo administradores. 👤 = el cliente dueño de los datos o un administrador. Los dos piden el token que devuelve el login en `Authorization: Bearer <token>`: sin una sesión vigente responden `401`.

| Recurso | Endpoints |
|---|---|
| Auth | `POST /api/auth/login` · `GET /api/auth/sesion` · `POST /api/auth/logout` · `POST /api/auth/recuperar` · `GET /api/auth/recuperar/{token}` · `POST /api/auth/restablecer` |
| Películas | `GET /api/peliculas` · `GET /api/peliculas/{id}` · `GET /api/peliculas/destacadas` · `GET /api/peliculas/proximos-estrenos` · 🔒 `POST /api/peliculas` · 🔒 `PUT`, `DELETE /api/peliculas/{id}` · 🔒 `PATCH /api/peliculas/{id}/estado` |
| Lista de espera | 👤 `POST /api/peliculas/{id}/lista-espera` · 👤 `DELETE /api/peliculas/{id}/lista-espera/{clienteId}` · 👤 `GET /api/clientes/{id}/lista-espera` |
| Cines | `GET /api/cines` · `GET /api/cines/{id}` · `GET /api/cines/{id}/salas` · 🔒 `POST /api/cines` · 🔒 `PUT`, `DELETE /api/cines/{id}` · 🔒 `PATCH /api/cines/{id}/estado` · 🔒 `POST /api/cines/{id}/salas` |
| Salas | `GET /api/salas` · 🔒 `PUT`, `DELETE /api/salas/{id}` · 🔒 `PATCH /api/salas/{id}/estado` |
| Funciones | `GET /api/funciones` · `GET /api/funciones/{id}` · `GET /api/funciones/{id}/butacas-disponibles` · `GET /api/funciones/{id}/precios` · `GET /api/funciones/{id}/combinables` · 🔒 `POST /api/funciones` · 🔒 `PUT`, `DELETE /api/funciones/{id}` · 🔒 `PATCH /api/funciones/{id}/cancelar` |
| Clientes | `POST /api/clientes` (registro) · 👤 `GET /api/clientes/{id}/compras` · 🔒 `GET /api/clientes` · 🔒 `GET`, `PUT`, `DELETE /api/clientes/{id}` |
| Mi cuenta (cualquier usuario, con su token) | `GET`, `PATCH`, `DELETE /api/usuarios/me` · `POST /api/usuarios/me/email` · `POST /api/usuarios/me/email/reenviar` · `DELETE /api/usuarios/me/email` · `POST /api/usuarios/me/email/confirmar` · `PUT /api/usuarios/me/contrasena` · `PATCH /api/usuarios/me/comunicaciones` · `POST /api/usuarios/me/exportar` |
| Compras | 👤 `POST /api/compras` · 👤 `GET /api/compras/{id}` · 👤 `PATCH /api/compras/{id}/cancelar` · 👤 `POST /api/compras/{id}/promocion` · `GET /api/compras/buscar?email=&codigo=` |
| Pagos | 👤 `POST /api/compras/{id}/pagos` · 👤 `GET /api/pagos/{id}` |
| Promociones | `GET /api/promociones/vigentes` · 🔒 `GET`, `POST /api/promociones` · 🔒 `PUT`, `DELETE /api/promociones/{id}` · 🔒 `PATCH /api/promociones/{id}/estado` |
| Arrepentimiento | `POST /api/arrepentimientos` · 🔒 `GET /api/admin/arrepentimientos` · 🔒 `PATCH /api/admin/arrepentimientos/{id}/aprobar` · 🔒 `PATCH /api/admin/arrepentimientos/{id}/rechazar` |
| Soporte | `POST /api/soporte` · 🔒 `GET /api/admin/soporte?estado=` · 🔒 `PATCH /api/admin/soporte/{id}/resolver` |
| Compras (admin) | 🔒 `GET /api/admin/compras` · 🔒 `GET /api/admin/compras/{id}` |
| Métricas | 🔒 `GET /api/admin/metricas?desde=&hasta=&cineId=` |
| Entradas | 🔒 `POST /api/entradas/{codigo}/validar` |
| Demo | `GET /api/demo/estado` · `GET /api/demo/mails` · 👤 `POST /api/demo/compras/{id}/comprobante` |

Detalles de los endpoints nuevos:

- **`GET /api/funciones`** acepta los filtros `peliculaId`, `cineId`, `fecha` (`2026-09-25`) y `formato` (`IMAX`). Por defecto no devuelve funciones de cines inactivos; el panel pide todo con `incluirInactivos=true` (lo mismo `/api/cines?incluirInactivos=true` y `/api/peliculas?incluirInactivas=true`).
- **`GET /api/funciones/{id}/combinables`** (doble función): funciones del mismo cine que terminan antes o empiezan después de la elegida, con al menos `margen-minutos` entre una y otra (el fin se estima con la duración más la publicidad), dentro de `ventana-horas`, de otra película y con butacas libres. Hasta 4 por lista, con `minutosEntre`.
- **`GET /api/compras/buscar?email=&codigo=`**: búsqueda pública de una compra (por número de compra o código de cualquier entrada) para el arrepentimiento y el soporte. Si el email o el código no coinciden, responde el mismo `404` (no revela si el email existe). Dice si la compra es elegible para arrepentirse y, si no, por qué.
- **`POST /api/arrepentimientos`** `{ email, codigo, nombre, motivo, confirmaAnulacion }`: dentro de los 10 días corridos de la compra y hasta 60 minutos antes de la función, anula las entradas, libera las butacas, registra el reembolso y devuelve el uso de la promoción. Fuera de plazo igual se registra como `FUERA_DE_PLAZO` para que la revise un administrador. Devuelve un código `ARR-XXXXXXXX`; pedirlo de nuevo para la misma compra devuelve la misma solicitud.
- **`POST /api/soporte`** `{ nombre, email, motivo, codigo?, mensaje, claveIdempotencia }`: crea una consulta `SOP-XXXXXXXX`. La `claveIdempotencia` (un UUID por formulario) evita duplicados.
- **`GET /api/admin/compras`**: filtros `codigo` (N° de compra o código de entrada, con o sin guiones), `email` (parcial), `cineId`, `estado`, `desde` y `hasta` (por fecha de compra), `pagina` (desde 0) y `tamano` (hasta 100). Responde `{ contenido, pagina, tamano, totalElementos, totalPaginas }`. `GET /api/admin/compras/{id}` devuelve la compra completa con el email del cliente, la promoción, el arrepentimiento y las consultas de soporte.
- **`GET /api/admin/metricas`** junta en un JSON todos los bloques del panel (resumen contra el período anterior, próximas funciones, ranking, conversión, por cine, franjas, promociones, tipos de entrada y asistencia). Las definiciones están en `MetricasService`: una venta es una compra confirmada; ingresos y entradas van por fecha de compra; la ocupación, por fecha de función y ponderada por capacidad.
- **`POST /api/entradas/{codigo}/validar`** `{ "cineId": 1 }`: ver "Validación de entradas".

- **`POST /api/demo/compras/{id}/comprobante`** `{ email }`: manda el PDF de una compra pagada (las entradas con su QR y el comprobante) a la dirección que escribe el visitante, porque las cuentas de prueba no reciben mails. Solo lo puede pedir quien hizo la compra (ni siquiera un administrador), la dirección no se guarda y hay un límite de 5 envíos por IP cada 15 minutos, además de los topes diarios. Si el mail no puede salir responde `503`. `GET /api/demo/mails` `{ activos }` dice si se pueden mandar, para que el front no lo ofrezca en vano.
- **`GET /api/demo/estado`** `{ lista, siembra }`: lo consulta la pantalla de carga del frontend. `lista` es `false` si no hay datos de demo, y `siembra` cambia cada vez que se vuelven a crear los datos.

Los `DELETE` de cines, salas, películas, funciones y promociones borran el registro solo si no tiene datos asociados. Si los tiene, responden `409` con lo asociado en `detalles` y lo que corresponde es desactivarlo (`PATCH .../estado` con `{"activo": false}`) o, en una función, cancelarla.

En `requests/cineclick-demo.http` hay ejemplos de todos los endpoints con las cuentas y los códigos del seed, para correr desde VS Code (extensión REST Client).

## Control de acceso y contraseñas

- Los endpoints de administración llevan la anotación `@SoloAdmin` (en el método o en el controller). `InterceptorAdmin` la verifica en un solo lugar: responde `401` sin sesión y `403` si no es un administrador activo.
- El login devuelve un token al azar que dura 7 días (`cineclick.sesion.duracion-horas`). La tabla `sesiones` guarda solo su hash. Cerrar sesión, cambiar la contraseña o desactivar al usuario lo anula, y si la base se crea de nuevo los tokens anteriores dejan de servir.
- `AccesoCliente` verifica que las compras, los pagos y la lista de espera sean del cliente de la sesión. Una compra ajena responde el mismo `404` que una que no existe.
- Las contraseñas se guardan con **BCrypt** (`spring-security-crypto` 6.3.10, sin Spring Security completo) y el login las compara con `matches()`. Las contraseñas en texto plano de bases anteriores se migran solas al arrancar.
- Los formularios públicos tienen un límite de pedidos por IP (`429` si se supera).
- **Login:** si el email o la contraseña no coinciden, responde siempre `401` con el mismo mensaje ("El email o la contraseña no son correctos"), sin decir cuál de los dos falló. Después de 5 intentos fallidos con el mismo email desde la misma IP en 15 minutos responde `429` ("Demasiados intentos. Probá de nuevo en N minutos"). Un login correcto borra el contador.
- **Registro:** `POST /api/clientes` exige `"aceptaTerminos": true` (si no, `400`) y guarda en el usuario la fecha y hora de aceptación (`aceptoTerminosEn`). Si el email ya tiene cuenta responde `409` ("Ya existe una cuenta con ese email"). La contraseña tiene que tener al menos 8 caracteres, una letra y un número.

## Recuperación de contraseña

1. **`POST /api/auth/recuperar`** `{ "email" }`: responde siempre `202` con el mismo cuerpo, exista o no la cuenta, así no sirve para averiguar qué emails están registrados. Si la cuenta existe, genera un token y manda por correo (`EmailService`, API de Brevo) el enlace `{cineclick.frontend.url}/restablecer?token=...`. Si la dirección es de ejemplo (`400`) o los mails no están disponibles (`503`), lo avisa, exista o no la cuenta. Límite: 3 pedidos por email e IP cada 15 minutos (`429`).
2. **`GET /api/auth/recuperar/{token}`**: `204` si el enlace sirve; `404` ("Este enlace venció o ya se usó") si venció, ya se usó o no existe. El front lo consulta al abrir el enlace, antes de mostrar el formulario.
3. **`POST /api/auth/restablecer`** `{ "token", "password" }`: valida el token y los mismos requisitos de contraseña que el registro, guarda la nueva con BCrypt, marca el token como usado y devuelve `{ mensaje, email }` (el front precarga el email en el login).

El token son 32 bytes de `SecureRandom` en base64url y solo viaja en el enlace: en la tabla `tokens_recuperacion` (entidad `TokenRecuperacion`) se guarda su hash SHA-256, con `expiraEn` (30 minutos) y `usadoEn`. Pedir un enlace nuevo borra los anteriores del usuario, así que solo sirve el último.

## Mi cuenta

Todos los endpoints de `/api/usuarios/me` operan sobre el usuario de la sesión (el del token), nunca sobre un id de la URL o del cuerpo. Sin sesión (o con un usuario desactivado) responden `401`. Las operaciones sensibles (cambiar el email o la contraseña, descargar los datos y eliminar la cuenta) piden la contraseña actual, la comparan con BCrypt y comparten el límite de intentos del login: una contraseña incorrecta es un `400` en el campo (`actual` o `contrasena`) y cuenta como intento fallido; al quinto en 15 minutos, `429`.

- **`GET /api/usuarios/me`**: nombre, apellido, email, rol, "cliente desde", los datos de cliente (teléfono, fecha de nacimiento, género, complejo preferido), `contrasenaModificadaEn`, `recibirNovedades` y, si hay un cambio de email sin confirmar, `emailPendiente` y su vencimiento.
- **`PATCH /api/usuarios/me`** `{ nombre, apellido, telefono, fechaNacimiento, genero, cinePreferidoId }`: con las mismas validaciones que el registro. Un administrador no tiene datos de cliente: solo se usan nombre y apellido.
- **Cambio de email:** `POST /me/email` `{ email, contrasena }` no lo cambia: manda al email nuevo un enlace `{cineclick.frontend.url}/cuenta/confirmar-email?token=...` que vence en 30 minutos (mismo mecanismo de token hasheado que la recuperación, tabla `tokens_cambio_email`). El email nuevo no puede tener cuenta (`409`). `POST /me/email/reenviar` manda otro enlace y `DELETE /me/email` cancela el cambio (3 envíos cada 15 minutos). `POST /me/email/confirmar` `{ token }` lo aplica (con la sesión del mismo usuario; si no, `404`) y avisa al email anterior.
- **`PUT /api/usuarios/me/contrasena`** `{ actual, nueva }`: la nueva cumple los requisitos del registro y no puede ser igual a la actual. Guarda `contrasenaModificadaEn` y cierra las demás sesiones de la cuenta.
- **`PATCH /api/usuarios/me/comunicaciones`** `{ recibirNovedades }`: la misma preferencia que activa la casilla "Quiero recibir novedades" del pago (`"recibirNovedades": true` en `POST /api/compras/{id}/pagos`; sin marcar no la apaga).
- **`POST /api/usuarios/me/exportar`** `{ contrasena }`: un JSON (`Content-Disposition: attachment`) con la cuenta, las compras (función, entradas, montos, estados y del pago solo marca y últimos 4 dígitos) y las solicitudes de arrepentimiento y soporte. Nunca incluye la contraseña ni el código de transacción. Es `POST` y no `GET` porque pide la contraseña, para que una sesión que quedó abierta no alcance para bajar los datos.
- **`DELETE /api/usuarios/me`** `{ contrasena }`: anonimiza la cuenta (nombre "Usuario eliminado", email `eliminado-{id}@cineclick.invalid`, contraseña reemplazada por una al azar, datos de cliente en `null`) y la desactiva. Las compras se conservan, así no cambian las métricas ni el registro de ventas; las reservas pendientes de pago se cancelan y liberan sus butacas. También se anonimizan el nombre y el email de sus solicitudes de arrepentimiento y soporte, se borra su lista de espera y sus enlaces pendientes. La última cuenta de administrador activa no se puede eliminar (`400`).
- **Cuentas de prueba:** las comparten todos los visitantes, así que cambiar su email o contraseña y eliminarlas responde `400`, y no se les manda el correo de recuperación (`ProteccionCuentasDemo`).

## Reglas de promociones

Una promoción tiene porcentaje y, opcionalmente: vigencia con fecha y hora, días de la semana (se comparan con el **día de la función**), tope de usos totales, tope de usos por usuario, "solo primera compra", máximo de entradas con descuento (se aplica a las de mayor precio) y monto máximo de descuento. Las reglas se validan al aplicar el código y otra vez al pagar; el uso se cuenta al pagar con un `UPDATE` atómico, así dos pagos simultáneos no superan el tope. Si deja de valer entre la reserva y el pago, se quita la promoción y la reserva sigue. Si el descuento cubre todo, el pago se confirma sin datos de tarjeta (`SIN_CARGO`). Un arrepentimiento aprobado devuelve el uso.

| Código del seed | Regla | Estado |
|---|---|---|
| `BIENVENIDA` | 100 % en 1 entrada, solo primera compra, 1 uso por usuario | Activa |
| `LUNMIEVIE20` | 20 % lunes, miércoles y viernes | Activa |
| `MIERCOLES50` | 50 % los miércoles, máximo 2 entradas con descuento | Activa |
| `FUGAZ30` | 30 %, tope de 50 usos (42 usados), vence en menos de 24 h | Activa |
| `ESTRENO10` | 10 %, sin restricciones | Activa |
| `PRIMAVERA15` | 15 % | Vencida |
| `CYBERCINE25` | 25 % con tope de $ 6.000 | Programada (semana que viene) |
| `PREESTRENO40` | 40 %, tope de usos | Agotada |

## Validación de entradas

`POST /api/entradas/{codigo}/validar` recibe solo el cine del puesto: el código alcanza para saber película, sala, butaca y horario. Responde `200` para todo código que existe (con película, cine, sala, butaca, inicio, tipo de entrada y `usadaEn`) y `404` si no existe:

| Resultado | Cuándo | ¿Marca la entrada? |
|---|---|---|
| `VALIDA` | Es de este cine y está dentro de la ventana de ingreso (60 min antes a 30 min después del inicio) | Sí: queda `USADA` con `usadaEn` |
| `YA_USADA` | Ya se usó; trae `usadaEn` (sirve para detectar capturas reenviadas) | No |
| `OTRO_CINE` | Es de otro cine | No |
| `FUERA_DE_HORARIO` | Es de este cine pero no está en la ventana; `motivo`: `DEMASIADO_TEMPRANO`, `FUNCION_TERMINADA` u `OTRO_DIA` | No |
| `ANULADA` | La compra se canceló, venció o se arrepintió | No |

Primero se calculan las condiciones y después se marca con un `UPDATE ... WHERE estado = 'EMITIDA'`: si dos puestos validan la misma entrada a la vez, solo uno recibe `VALIDA`.

## Errores

Todos los errores devuelven el mismo formato JSON:

```json
{
  "timestamp": "2026-09-19T10:15:00",
  "status": 409,
  "error": "Conflict",
  "mensaje": "La butaca A1 ya no esta disponible",
  "path": "/api/compras",
  "detalles": []
}
```

| Código | Cuándo |
|---|---|
| 400 | Datos inválidos (el detalle de cada campo va en `detalles`), JSON mal formado o una regla de negocio que no se cumple |
| 401 | Login incorrecto (el mismo mensaje si falla el email o la contraseña), o endpoint que pide sesión sin una vigente |
| 403 | Endpoint de administración con la sesión de un cliente, o datos de otro cliente |
| 404 | No existe el recurso o el endpoint |
| 405 | Método HTTP no soportado |
| 409 | Butaca ya vendida, email ya registrado o registro con datos asociados |
| 429 | Demasiados pedidos desde la misma IP en un formulario público, 5 logins fallidos o 3 pedidos de recuperación en 15 minutos |
| 500 | Error inesperado del servidor |

## Reglas de negocio principales

- Una función no puede superponerse con otra en la misma sala, tiene que ser a futuro, usar un formato que la película tenga y empezar en un horario que termine en 0 o 5 (`19:30`, `22:15`).
- Las butacas de una compra tienen que ser de la sala de la función y estar libres. Una reserva dura 8 minutos; si no se paga, se cancela sola.
- El pago es simulado: se mandan solo la marca y los últimos 4 dígitos (`"0002"` simula un rechazo) y `"aceptaTerminos": true`.
- **Venta doble de una butaca:** además del chequeo en `CompraService`, la tabla `entradas` tiene una restricción única sobre `funcion_id + butaca_id + vigente`. Si dos personas compran la misma butaca a la vez, la base acepta solo la primera y la segunda recibe un `409`. Al cancelar una entrada, `vigente` pasa a `NULL` y la butaca se puede volver a vender.

## Tests

```bash
./mvnw test
```

Son 73 tests de integración que levantan la app con una base en memoria y sus propios datos (`DatosDePrueba`, perfil `test`, sin el seed de demo). Cubren el CRUD, las validaciones y los códigos de error, el flujo de compra, las reglas de promociones (incluido el tope con pagos simultáneos), el arrepentimiento, la doble función, las métricas, el acceso de administrador en cada grupo de endpoints, BCrypt, las compras del admin, los horarios redondos, la validación de entradas (cada resultado y cada motivo, con un reloj de prueba, y dos validaciones simultáneas), el límite de intentos de login, la aceptación de términos en el registro la recuperación de contraseña (misma respuesta con un email inexistente, token usado, vencido o reemplazado por uno nuevo, y login con la contraseña nueva) y Mi cuenta (que un usuario no pueda tocar los datos de otro, el cambio de email que se aplica recién al confirmar, el cambio de contraseña, el export sin la contraseña, la eliminación con sus compras y reservas, y la última cuenta admin). Los mails se prueban contra un mock de `EmailService` o un Brevo simulado (`EmailTests`), así que no se manda ningún correo real.

## Limitaciones conocidas

- **Correos solo para la cuenta y el comprobante.** Se mandan por la API de Brevo (ver `CONFIGURAR_EMAIL.md`) los enlaces para recuperar la contraseña y confirmar un cambio de email, el aviso de ese cambio y un PDF con las entradas y el comprobante de cada pago aprobado. Los códigos de arrepentimiento y soporte se siguen mostrando solo en pantalla. Si Brevo falla, el error queda en el log y la API responde igual. El registro no verifica que el mail sea de quien lo escribe; por eso hay topes diarios.
- **Los límites de intentos viven en memoria.** El contador de logins fallidos y de pedidos de recuperación se pierde al reiniciar el backend y no se comparte entre varias instancias.
- **El tiempo de respuesta de `POST /api/auth/recuperar` puede delatar si el email existe.** El cuerpo y el código son los mismos, pero cuando la cuenta existe el correo se manda dentro del mismo pedido y tarda más. Se resolvería mandándolo en segundo plano.
- **Pagos simulados.** No hay pasarela de pagos.
# Devown

Plataforma de conexión y colaboración profesional. Proyecto final de DAM 2026-2027.

Un profesional publica o encuentra una oportunidad, forma un equipo con condiciones acordadas, trabaja en un
espacio compartido y, al terminar, conserva las valoraciones y los contactos para volver a colaborar.

## Estructura

| Carpeta | Contenido |
|---|---|
| `backend/` | API REST y WebSocket: Java 21, Spring Boot 4.2, Spring Security, MongoDB |
| `frontend/` | Web y Android: Angular 22, Ionic 9, Capacitor 9 |
| `database/seed/` | Datos de ejemplo en JSON, un archivo por colección |
| `docker-compose.yml` | MongoDB 7 para desarrollo |
| `vercel.json`, `backend/Dockerfile.vercel` | Despliegue en Vercel |

## Requisitos

- JDK 21 o posterior (el código se genera para Java 21)
- Node.js 24 (versión con la que se ha probado)
- Docker Desktop, o un MongoDB 7 o posterior propio
- Android Studio, con la plataforma Android 37, solo para compilar la app

## Arranque

```bash
cp .env.example .env              # cambia las contraseñas y JWT_SECRET
docker compose up -d mongodb

cd backend
./mvnw spring-boot:run            # en Windows: .\mvnw.cmd spring-boot:run

cd ../frontend                    # en otra terminal
npm install
npx ionic serve                   # o npm start; abre http://localhost:8100
```

- Swagger UI: http://localhost:8080/swagger-ui.html
- Contrato OpenAPI: http://localhost:8080/v3/api-docs (se puede importar en Postman)
- Peticiones para IntelliJ: `backend/requests/devown.http`

Desde IntelliJ, el directorio de trabajo debe ser `backend/`, para que encuentre `../.env`.

En Windows, clona el repositorio en una ruta corta (por ejemplo `C:\dev\devown`): el compilador de Sass falla con
rutas de más de 260 caracteres.

### Datos de ejemplo

Con `SEED_DATA=true` la API carga `database/seed` al arrancar, solo si la base de datos está vacía. La contraseña de todas las cuentas es `Devown1234`.

| Cuenta | Para probar |
|---|---|
| `alex@devown.test` | Plan Pro, colaborador en un proyecto activo, chats y solicitudes |
| `laura@devown.test`, `daniel@devown.test` | Colaboradores y contactos |
| `marta@devown.test` | Propietaria de Estudio Norte (plan Business) |
| `pablo@devown.test` | Propietario de Agencia Creativa |
| `admin@devown.test` | Administración: denuncias, cuentas y registro |

Estas cuentas son públicas: usa `SEED_DATA=false` en cualquier entorno real. El rol de administrador no se puede
obtener desde la aplicación; se asigna en MongoDB:

```js
db.users.updateOne({ email: "persona@ejemplo.com" }, { $set: { role: "ADMIN" } })
```

### Correo y acceso con Google

Los dos son opcionales y se configuran en `.env`:

- **Correo de recuperación.** `MAIL_USERNAME` y `MAIL_PASSWORD`. Con Gmail hay que activar la verificación en dos pasos y
  crear una [contraseña de aplicación](https://myaccount.google.com/apppasswords). Sin ellos, con `LOG_RESET_TOKEN=true`
  el código solo aparece en la consola de la API.
- **Continuar con Google.** `GOOGLE_CLIENT_ID`: en [Google Cloud](https://console.cloud.google.com/apis/credentials), un ID
  de cliente OAuth de tipo «Aplicación web» con los orígenes de JavaScript `http://localhost` y `http://localhost:8100`.
  Solo funciona en la web; en Android el botón no aparece.

## Android

```bash
cd frontend
npx ionic build && npx cap sync android
adb reverse tcp:8080 tcp:8080     # conecta el localhost del dispositivo con el ordenador
npx cap open android              # y ejecutar desde Android Studio
```

`adb reverse` sirve para el emulador y para un móvil por USB, y hay que repetirlo al reconectar el dispositivo.
La dirección `10.0.2.2` no funciona en Android 17 sin un permiso adicional de red local.

La app permite HTTP sin cifrar para poder usar la API local. Antes de publicarla hay que servir la API por HTTPS,
cambiar `apiUrl` en `src/environments/environment.ts` y quitar `server` de `capacitor.config.ts`.

## Despliegue en Vercel

`vercel.json` define un solo proyecto con dos servicios en el mismo dominio: la web (estática) y la API, que se ejecuta
en un contenedor a partir de `backend/Dockerfile.vercel`. `/api` y `/ws` van a la API; el resto, a la web.

Variables de entorno del proyecto en Vercel:

| Variable | Valor |
|---|---|
| `MONGODB_URI` | Conexión a un MongoDB Atlas. La API usa siempre la base de datos `devown` |
| `JWT_SECRET` | Texto aleatorio de al menos 32 caracteres, distinto del de desarrollo |
| `WEB_URL` | Dirección pública de la web, para los enlaces de los correos |
| `MAIL_USERNAME`, `MAIL_PASSWORD` | Opcionales. Sin ellas nadie puede recuperar su contraseña |
| `DEMO_DATA` | Opcional. `on` carga perfiles, organizaciones y publicaciones de muestra, marcados con «(demo)» y sin acceso; `remove` los quita |
| `GOOGLE_CLIENT_ID` | Opcional. Hay que añadir el dominio a los orígenes de JavaScript del cliente OAuth |

- La API se detiene cuando no se usa, y la primera petición tarda más mientras arranca.
- El WebSocket se corta cada pocos minutos, por la duración máxima de Vercel; la web se reconecta y recupera lo pendiente.
- `REALTIME_CLUSTER=true` (ya en la imagen) reparte el chat entre instancias con un change stream de MongoDB.

## Pruebas

```bash
cd backend
./mvnw test
```

Necesitan un MongoDB sin autenticación en `localhost:27017`, o la dirección de otro en `MONGODB_TEST_URI`. Usan la
base `devown_test`, **que se vacía en cada ejecución**. Con el MongoDB de `docker-compose.yml`:

```bash
MONGODB_TEST_URI="mongodb://devown:TU_PASSWORD@localhost:27017/devown_test?authSource=admin" ./mvnw test
```

Cubren el recorrido de la oportunidad a la valoración, los permisos y el aislamiento entre organizaciones, y el
chat por WebSocket. El frontend no tiene pruebas automáticas.

## Requisitos funcionales

| Requisito | Backend (`com.devown`) | Pantalla |
|---|---|---|
| RF01 Cuentas | `auth`, `user` | Acceso, registro y recuperación |
| RF02 Perfil, foto, portfolio, currículum, conexiones (GitHub, GitLab, LinkedIn), copia de datos y borrado de cuenta | `user`, `file`, `account` | Mi perfil, Perfil, Configuración |
| RF03 Organizaciones y roles | `organization` | Organizaciones |
| RF04 Oportunidades (con orden por compatibilidad), profesionales, solicitudes e invitaciones | `opportunity`, `user` | Oportunidades, Profesionales, Solicitudes |
| RF05 Seguimiento, contactos y publicaciones | `network`, `post` | Inicio, Mi red |
| RF06 Chat, bloqueo y denuncias | `chat`, `network`, `moderation` | Mensajes, Administración |
| RF07 Equipo, permisos, tareas y entregas | `project` | Proyecto |
| RF08 Remuneración acordada y sus cambios | `project` | Proyecto > Acuerdos |
| RF09 Cierre y valoraciones | `project`, `review` | Proyecto > Valorar |
| RF10 Historial y avisos | `audit`, `review`, `notification` | Perfil, Proyecto > Actividad, Avisos |

Cada módulo sigue `dto/` + `model/` + repository + service + controller. Lo común (errores, paginación, seguridad)
está en `common`.

## Reglas principales

- **Acuerdos.** Un colaborador no entra en el proyecto hasta aceptar sus condiciones. Cada cambio crea una versión
  nueva y las anteriores se conservan. Solo ven un acuerdo la persona interesada y quien gestiona los acuerdos.
- **Tareas.** Un colaborador solo mueve las suyas; con el permiso de tareas puede gestionarlas todas.
- **Mensajes.** Quien no es contacto ni colaborador envía una solicitud, que la otra persona acepta o rechaza.
- **Valoraciones.** Una por persona y proyecto, solo cuando el proyecto ha terminado.

| | Free | Pro (9,99 €/mes) | Business (24,99 €/mes) |
|---|---|---|---|
| Se aplica a | Persona u organización | Persona | Organización |
| Oportunidades y proyectos propios activos | 3 | Sin límite | Sin límite |
| Cambiar un acuerdo ya aceptado | No | Sí | En sus proyectos |
| Filtro por presupuesto y estadísticas | No | Sí | No aplica |
| Miembros de la organización | 3 | No aplica | Sin límite |
| Roles personalizados | No | No aplica | Sí |

Los planes se activan sin cobro. Devown registra los importes acordados, pero no realiza pagos.

## Seguridad

- Contraseñas con BCrypt; token de acceso de 15 minutos y token de renovación rotatorio, guardado como hash.
- Los permisos se comprueban en la API y en el WebSocket; la interfaz solo oculta lo que no se puede hacer.
- Una cuenta suspendida pierde el acceso en la siguiente petición.
- Los archivos se guardan en MongoDB (GridFS) y se descargan con autorización. Currículum: PDF de hasta
  4 MB; entregas: hasta 4 MB; foto de perfil: JPG, PNG o WebP de hasta 2 MB, visible para quien ve el perfil.
- `.env` no se sube a Git. En producción usa `LOG_RESET_TOKEN=false`: en desarrollo el código para recuperar la
  contraseña se escribe también en la consola.
- Al entrar con Google en una cuenta cuyo correo no estaba verificado, se anulan su contraseña y sus sesiones: así nadie
  conserva el acceso a una cuenta creada con el correo de otra persona.

- Al borrar una cuenta se eliminan el perfil, los archivos, las publicaciones y la red. Los mensajes enviados, los proyectos
  terminados y las valoraciones escritas se conservan sin nombre, porque también son de otras personas.
- Los repositorios del perfil se piden a la API pública de GitHub, que admite 60 consultas por hora: se guardan una hora.

## Fuera de esta versión

Pagos reales, notificaciones push, calendario y versión para iOS.

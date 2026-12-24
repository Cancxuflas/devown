# Devown

Plataforma de conexión y colaboración profesional. Proyecto final DAM 2026-2027.

## Estructura

- `backend/`  API REST + WebSocket (Java 21, Spring Boot 4.2, MongoDB)
- `frontend/` Web y Android (Ionic, Angular, Capacitor) — pendiente
- `docker-compose.yml` MongoDB para desarrollo

## Requisitos

- JDK 21
- Node.js 20+ (LTS)
- Docker Desktop
- Android Studio (solo para compilar Android)

## Arranque

```bash
cp .env.example .env              # edita contraseñas y JWT_SECRET
docker compose up -d mongodb
cd backend
./mvnw spring-boot:run            # o ejecutar BackendApplication desde IntelliJ
```

- Swagger UI: http://localhost:8080/swagger-ui.html
- Peticiones de prueba para IntelliJ: `backend/requests/devown.http`

Si ejecutas desde IntelliJ, el directorio de trabajo debe ser `backend/` (así encuentra `../.env`).

## Backend: estructura de paquetes (`com.devown`)

| Paquete | Contenido |
|---|---|
| `common/config` | Propiedades `app.*`, auditoría de Mongo, OpenAPI |
| `common/security` | Filtro JWT, CORS, manejo de 401/403, `CurrentUser` |
| `common/exception` | `ApiException` y manejo global de errores (formato único `ApiError`) |
| `common/pagination` | `PageParams` (máx. 50 por página) y `PageResponse` |
| `auth` | Registro, login, refresh con rotación, logout, recuperación de contraseña |
| `user` | Perfil, habilidades, portfolio, visibilidad, búsqueda de profesionales |
| `organization` | Organizaciones, membresías, roles y permisos, invitaciones |

Cada módulo sigue `dto/` + `model/` + repository + service + controller.

## Endpoints actuales (`/api/v1`)

- `auth`: `POST register | login | refresh | logout | forgot-password | reset-password`
- `users`: `GET /me`, `PATCH /me`, `GET /{id}`, `GET ?q=&skill=&page=&size=`
- `organizations`: crear, listar las mías, detalle, editar, roles, miembros (paginado),
  invitar, cambiar rol, expulsar/salir, invitaciones propias (aceptar/rechazar)

## Pendiente (siguientes módulos)

`opportunity` (+ solicitudes), `project` (tareas, entregas, acuerdos), `review`, `network`
(seguir, contactos, publicaciones), `chat` (WebSocket/STOMP), `notification`, `file` (CV y entregables).

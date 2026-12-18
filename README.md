# User Service API

A REST API for user management and authentication built with Java 17, Spring Boot, Spring Security, JWT, and MongoDB.

The service provides stateless authentication, role assignment, BCrypt password encoding, a protected sample endpoint, and an Actuator health endpoint. The OpenAPI 3.1 contract is available in [`openapi.yaml`](./openapi.yaml). A Swagger UI dependency is not currently configured.

## Features

- User and role persistence with Spring Data MongoDB.
- Login with form-encoded username and password.
- JWT access and refresh token generation and validation.
- Stateless Spring Security filters and authority-based authorization.
- BCrypt password encoding for newly-created users.
- Startup seeding of demo users and roles by `UserDataBuilder`.
- Standardized JSON errors for most API and security failures.
- Spring Boot Actuator health endpoint.
- Spring Boot DevTools for development-time application restarts after classpath changes.

## Technology

| Technology | Purpose |
|---|---|
| Java 17 | Runtime and language |
| Spring Boot 3.5.8 | Application framework |
| Spring Security | Authentication and authorization |
| Spring Data MongoDB | MongoDB persistence |
| Auth0 Java JWT | JWT creation and verification |
| Spring Boot Actuator | Application health endpoint |
| Spring Boot DevTools | Development-time restart |
| Maven Wrapper | Build and dependency management |
| Lombok | Boilerplate reduction |

## Project layout

```text
src/main/java/io/getarrays/userservice
├── domain/       User, Role, and role-assignment request models
├── exception/    API error models, application exceptions, and REST advice
├── filter/       JWT authentication and authorization filters
├── repo/         Spring Data MongoDB repositories
├── resources/    REST controllers and sample response
├── security/     Security filter chain and security error handlers
├── service/      User and role business logic
└── utils/        Startup demo data builder
```

## Requirements and configuration

- Java 17
- MongoDB reachable by the application

The application selects the `local` profile by default. MongoDB connection properties are read from `spring.data.mongodb.uri` and `spring.data.mongodb.database` in `src/main/resources/application.properties`.

For a local, untracked configuration, place `application-local.properties` in the project root and set:

```properties
spring.data.mongodb.uri=mongodb://localhost:27017
spring.data.mongodb.database=userservice
```

Alternatively, provide `MONGODB_URI`, which is referenced by the default properties file.

**PowerShell**

```powershell
$env:MONGODB_URI = "mongodb://localhost:27017"
.\mvnw.cmd spring-boot:run
```

**Linux / macOS**

```bash
export MONGODB_URI='mongodb://localhost:27017'
./mvnw spring-boot:run
```

Do not commit database credentials or connection strings containing secrets.

## Run and test

Start the application from the project root:

```powershell
.\mvnw.cmd spring-boot:run
```

Run the test suite and package the application:

```powershell
.\mvnw.cmd clean install
```

The default base URL is `http://localhost:8080`.

Spring Boot DevTools is included in the Maven project with runtime scope. During development, it restarts the application after compiled classpath changes; it does not compile source code by itself. Ensure the IDE or Maven recompiles changed files. Actuator does not provide code live reload.

## Startup demo data

`UserDataBuilder` creates these roles when the application starts:

- `ROLE_USER`
- `ROLE_MANAGER`
- `ROLE_ADMIN`
- `ROLE_SUPER_ADMIN`

It also creates the following demo accounts if they do not already exist. The demo password is `123456`.

| Username | Assigned roles |
|---|---|
| `pixinguinha` | `ROLE_SUPER_ADMIN` |
| `moacir_santos` | `ROLE_USER`, `ROLE_MANAGER` |
| `garoto` | `ROLE_MANAGER` |
| `baden_powell` | `ROLE_USER`, `ROLE_ADMIN` |

The builder adds missing users and role assignments at startup. Use a disposable development database: the seeded accounts and weak demo password are not suitable for production.

## Authentication

### Login

Send credentials as `application/x-www-form-urlencoded`, not JSON:

```bash
curl --location --request POST 'http://localhost:8080/api/login' \
  --header 'Content-Type: application/x-www-form-urlencoded' \
  --data-urlencode 'username=pixinguinha' \
  --data-urlencode 'password=123456'
```

A successful login returns:

```json
{
  "access_token": "<JWT>",
  "refresh_token": "<JWT>"
}
```

Use the **access token** for protected operations:

```http
Authorization: Bearer <access_token>
```

The current implementation sets both token lifetimes to 10 minutes.

### Refresh

Send the **refresh token** as a Bearer token:

```bash
curl --location --request GET 'http://localhost:8080/api/token/refresh' \
  --header 'Authorization: Bearer <refresh_token>'
```

On success, the response contains a new access token and the same refresh token.

## API endpoints

The detailed request and response contract, including error codes, is in [`openapi.yaml`](./openapi.yaml).

| Method | Path | Authentication / authorization | Description |
|---|---|---|---|
| `POST` | `/api/login` | Public | Authenticate with form fields and issue tokens |
| `GET` | `/api/token/refresh` | Refresh token required by controller | Issue a new access token |
| `GET` | `/api/sample` | Valid access token | Return the authenticated subject and token authorities |
| `GET` | `/api/users` | Any authenticated user | List users |
| `POST` | `/api/user/save` | `ROLE_ADMIN` | Create or save a user |
| `POST` | `/api/role/save` | Any authenticated user | Create a role or return the existing role with the same name |
| `POST` | `/api/form/addtouser` | Any authenticated user | Assign a role to a user |
| `GET` | `/actuator/health` | Any authenticated user under the current security chain | Report application health |

The current `GET /api/user/**` rule requires `ROLE_USER`, but `/api/users` is plural and does not match that rule; it falls through to the general authenticated rule. Role creation and role assignment also currently require authentication only, not `ROLE_ADMIN`.

### Sample token check

```bash
curl --location --request GET 'http://localhost:8080/api/sample' \
  --header 'Authorization: Bearer <access_token>' \
  --header 'Accept: application/json'
```

Example response:

```json
{
  "message": "Authenticated request",
  "username": "pixinguinha",
  "authorities": ["ROLE_SUPER_ADMIN"]
}
```

### Create a user

```bash
curl --location --request POST 'http://localhost:8080/api/user/save' \
  --header 'Authorization: Bearer <admin_access_token>' \
  --header 'Content-Type: application/json' \
  --data '{
    "name": "John Doe",
    "username": "john",
    "password": "change-me"
  }'
```

The service encodes the password before persistence. **Current limitation:** the response serializes the `User` entity, including its encoded `password` property. Do not expose this endpoint outside a trusted development environment until responses use a DTO that excludes the password.

## Errors

Most API and security errors use this JSON shape:

```json
{
  "timestamp": "2026-12-18T12:00:00Z",
  "status": 401,
  "error": "Unauthorized",
  "code": "AUTHENTICATION_REQUIRED",
  "message": "Authentication is required",
  "path": "/api/sample"
}
```

Common statuses include:

| Status | Example codes | Meaning |
|---|---|---|
| `400` | `MISSING_CREDENTIALS`, `INVALID_REQUEST`, `MALFORMED_REQUEST`, `INVALID_PARAMETER` | Invalid or incomplete request |
| `401` | `INVALID_CREDENTIALS`, `AUTHENTICATION_REQUIRED`, `INVALID_ACCESS_TOKEN` | Authentication is missing or invalid |
| `403` | `ACCESS_DENIED` | Authenticated request lacks a required authority |
| `404` | `USER_NOT_FOUND`, `ROLE_NOT_FOUND`, `ENDPOINT_NOT_FOUND` | Referenced entity or route does not exist |
| `409` | `USER_ALREADY_EXISTS`, `RESOURCE_ALREADY_EXISTS` | Duplicate resource |
| `500` | `INTERNAL_SERVER_ERROR`, `TOKEN_GENERATION_FAILED`, `INVALID_USER_STATE` | Unexpected or internal failure |
| `503` | `DATABASE_UNAVAILABLE`, `AUTHENTICATION_SERVICE_UNAVAILABLE` | Database or authentication dependency unavailable |

**Refresh endpoint exception:** the current controller catches all exceptions while processing a supplied refresh token and returns `403` with a legacy `{"error_message":"..."}` body and an `error` response header. If the Authorization header is missing, it currently throws a generic exception that is returned as `500`. These responses are documented separately in the OpenAPI contract and should be standardized in a future change.

## Actuator and API documentation

With the current default Actuator configuration, the health endpoint is available at `/actuator/health`. Only the standard health endpoint is exposed unless management properties are changed. The application's current security chain requires an access token for this path.

```bash
curl --location --request GET 'http://localhost:8080/actuator/health' \
  --header 'Authorization: Bearer <access_token>'
```

The OpenAPI 3.1 contract is maintained in [`openapi.yaml`](./openapi.yaml) and can be opened in Swagger Editor or imported into API clients. Springdoc / Swagger UI is not a project dependency, so `/swagger-ui` is not currently provided by the application.

## Security notes

This project is educational and is **not production-ready**:

- The JWT HMAC signing secret is hardcoded in the authentication and authorization filters.
- Demo users are created with the weak password `123456`.
- The refresh endpoint has legacy error behavior described above.
- User responses currently include the encoded password field.
- Role creation and role assignment are available to any authenticated user.
- `/api/users` currently requires authentication but no specific role.

Before production use, externalize signing secrets, protect management endpoints, use response DTOs, tighten role policies, define a secure token lifecycle, and review the demo data initializer.

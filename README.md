# User Service API

A REST API for user management and authentication built with Java 25, Spring Boot, Spring Security, JWT, and MongoDB.

The service provides stateless authentication, role assignment, BCrypt password encoding, a protected sample endpoint, and an Actuator health endpoint. The OpenAPI 3.1 contract is available in [`openapi.yaml`](./openapi.yaml) and interactive Swagger UI is served at `/swagger-ui/index.html`.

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
| Java 25 LTS | Runtime and language |
| Spring Boot 4.2.1 | Application framework |
| Spring Security | Authentication and authorization |
| Spring Data MongoDB | MongoDB persistence |
| Auth0 Java JWT | JWT creation and verification |
| Spring Boot Actuator | Application health endpoint |
| Spring Boot DevTools | Development-time restart |
| Maven Wrapper | Build and dependency management |
| Lombok | Boilerplate reduction |

## Project layout

```text
src/main/java/io/grimorio/userservice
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

- Java 25 LTS
- MongoDB reachable by the application

The application selects the `local` profile by default. MongoDB connection properties are read from `spring.data.mongodb.uri` and `spring.data.mongodb.database`. JWT signing requires `JWT_SECRET` (at least 32 bytes); do not reuse the MongoDB password as the JWT secret.

For a local, untracked configuration, place `application-local.properties` in the project root and set:

```properties
spring.data.mongodb.uri=${MONGODB_URI}
spring.data.mongodb.database=userservice
app.security.jwt.secret=${JWT_SECRET}
```

Set `MONGODB_URI` to the Atlas connection string and keep both it and `JWT_SECRET` out of tracked files.

**PowerShell**

```powershell
$secretBytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($secretBytes)
$env:JWT_SECRET = [Convert]::ToBase64String($secretBytes)
$rng.Dispose()
.\mvnw.cmd spring-boot:run
```

**Linux / macOS**

```bash
export JWT_SECRET="$(openssl rand -base64 32)"
./mvnw spring-boot:run
```

These commands generate a fresh JWT secret for the current terminal session; restarting with a different secret invalidates previously issued tokens. Do not commit database credentials, connection strings, or JWT secrets.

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

### Automated API QA

The API contract is maintained in [`openapi.yaml`](./openapi.yaml), and Swagger UI uses this same file at runtime. The endpoint suite uses Spring Boot `MockMvc` to exercise routing, form/JSON binding, security filters, response serialization, and exception mapping without starting a browser:

```powershell
.\mvnw.cmd "-Dtest=ApiResourcesIntegrationTests,UserserviceApplicationTests,UserServiceImplTests" test
```

The integration cases cover login and token refresh, sample and health resources, user listing and updates, user creation, role creation, and role assignment. Positive and negative cases check token/role authorization, documented status and error codes, password redaction, partial-update semantics, and service-unavailable behavior. `UserServiceImplTests` covers business rules such as password encoding, duplicate users/roles, required fields, and update semantics.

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

### Per-client token claims

An administrator can choose additional claims for a client. The user's
`clientDetails` (accepted when creating the user) supplies optional values such
as email, tenant, department, scopes, and permissions. The `roles` claim is
always retained for compatibility; configured claims without a value are
omitted.

```http
PUT /api/token/configurations/acme
Authorization: Bearer <admin_access_token>
Content-Type: application/json

{"claims":["user_id","email","tenant_id","scope","permissions","client_id"]}
```

Only the allowlisted claims can be selected. A `ROLE_SUPER_ADMIN` does not
implicitly receive access to this endpoint; it requires `ROLE_ADMIN`.

### Token debugging

`ROLE_SUPER_ADMIN` can submit a JWT to `POST /api/token/debug`. The response
includes its header, claims, and whether signature and time validations pass.
Claims are untrusted when validation fails. The endpoint never returns the JWT
string or signing key; avoid sending production credentials to it.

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
| `GET`, `PUT` | `/api/token/configurations/{clientId}` | `ROLE_ADMIN` only | Read or configure additional JWT claims for a client |
| `POST` | `/api/token/debug` | `ROLE_SUPER_ADMIN` | Inspect a supplied JWT without returning the raw token |
| `GET` | `/api/sample` | Valid access token | Return the authenticated subject and token authorities |
| `GET` | `/api/users` | `ROLE_USER` or `ROLE_SUPER_ADMIN` | List users |
| `PATCH` | `/api/user/{username}` | `ROLE_SUPER_ADMIN` | Update a user's name, password, or roles |
| `POST` | `/api/user/save` | `ROLE_ADMIN` or `ROLE_SUPER_ADMIN` | Create or save a user |
| `POST` | `/api/role/save` | `ROLE_SUPER_ADMIN` | Create a role or return the existing role with the same name |
| `POST` | `/api/form/addtouser` | `ROLE_SUPER_ADMIN` | Assign a role to a user |
| `GET` | `/actuator/health` | Any authenticated user under the current security chain | Report application health |

`ROLE_SUPER_ADMIN` can list and update users and manage roles; `ROLE_USER` can list users.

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

The OpenAPI 3.1 contract is maintained in [`openapi.yaml`](./openapi.yaml), served at `/openapi.yaml`, and displayed at `/swagger-ui/index.html`. API documentation endpoints are public; protected API operations still require the documented bearer token and roles.

## Security notes

This project is educational and is **not production-ready**:

- The JWT HMAC signing secret is hardcoded in the authentication and authorization filters.
- Demo users are created with the weak password `123456`.
- The refresh endpoint has legacy error behavior described above.
- User responses exclude the password field.
- Role creation and assignment require `ROLE_SUPER_ADMIN`.
- `/api/users` requires `ROLE_USER` or `ROLE_SUPER_ADMIN`; user updates require `ROLE_SUPER_ADMIN`.

Before production use, externalize signing secrets, protect management endpoints, use response DTOs, tighten role policies, define a secure token lifecycle, and review the demo data initializer.

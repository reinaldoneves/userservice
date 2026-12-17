# User Service API

A REST API for user management and authentication built with Java, Spring Boot, Spring Security, JWT, and MongoDB.

This project implements a user and role management service with stateless authentication, password encryption, role-based access control, and JWT token generation and validation.

## Features

- User registration and persistence
- Role creation and management
- Assign roles to users
- Authentication using username and password
- JWT access token generation
- Refresh token endpoint
- Stateless authentication with Spring Security
- Password encryption using BCrypt
- Role-based authorization
- MongoDB persistence using Spring Data MongoDB

## Tech Stack

| Technology | Purpose |
|---|---|
| Java 17 | Programming language |
| Spring Boot 3.5 | Application framework |
| Spring Security | Authentication and authorization |
| Spring Data MongoDB | Document persistence |
| MongoDB | Document database |
| JWT (Auth0 Java JWT) | Token generation and validation |
| Maven | Dependency management and build |
| Lombok | Boilerplate reduction |

## Architecture

The application is organized into separate components responsible for API endpoints, business logic, persistence, authentication, and authorization.

```text
src/main/java/io/getarrays/userservice
├── domain
│   ├── User.java
│   ├── Role.java
│   └── RoleToUserForm.java
├── filter
│   ├── CustomAuthenticationFilter.java
│   └── CustomAuthorizationFilter.java
├── repo
│   ├── UserRepo.java
│   └── RoleRepo.java
├── resources
│   └── UserResource.java
├── security
│   └── SecurityConfig.java
└── service
    ├── UserService.java
    └── UserServiceImpl.java
```

### Main Components

- **Resources:** REST endpoints for user and role operations.
- **Services:** Business logic for user persistence, role management, and authentication.
- **Repositories:** Database access using Spring Data MongoDB.
- **Domain:** User and role documents.
- **Security:** Spring Security configuration and custom authentication and authorization filters.

## API Endpoints

Base path: `/api`

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/login` | Authenticate a user and generate JWT tokens |
| GET | `/api/users` | Retrieve the list of users |
| POST | `/api/user/save` | Create a user |
| POST | `/api/role/save` | Create a role |
| POST | `/api/form/addtouser` | Assign a role to a user |
| GET | `/api/token/refresh` | Generate a new access token using a refresh token |

## Authentication Flow

1. The client submits username and password to the login endpoint.
2. Spring Security authenticates the credentials using the configured `UserDetailsService` and BCrypt password encoder.
3. Upon successful authentication, the application generates an access token and a refresh token.
4. The client includes the access token in subsequent requests using the `Authorization` header.
5. The custom authorization filter validates the JWT and extracts the user's authorities.
6. The refresh endpoint validates the refresh token and issues a new access token.

### Token Response

Successful authentication returns JSON containing the access and refresh tokens:

```json
{
  "access_token": "eyJ...",
  "refresh_token": "eyJ..."
}
```

### Authenticated Requests

Include the access token in the request header:

```http
Authorization: Bearer <access_token>
```

## Getting Started

### Prerequisites

- Java 17
- Maven (or Maven Wrapper)
- MongoDB Atlas or a reachable MongoDB instance

### Database Setup

Set the `MONGODB_URI` environment variable to your MongoDB connection URI. The application uses the `userservice` database. Keep credentials out of source control and URL-encode special characters in the URI password.

**Windows PowerShell**

```powershell
$env:MONGODB_URI = "mongodb+srv://<username>:<password>@<cluster>/?retryWrites=true&w=majority"
.\mvnw.cmd spring-boot:run
```

**Linux / macOS**

```bash
export MONGODB_URI='mongodb+srv://<username>:<password>@<cluster>/?retryWrites=true&w=majority'
./mvnw spring-boot:run
```

### Running the Application

Clone the repository:

```bash
git clone https://github.com/reinaldoneves/userservice.git
cd userservice
```

Run using the Maven Wrapper:

**Linux / macOS**

```bash
./mvnw spring-boot:run
```

**Windows**

```bat
mvnw.cmd spring-boot:run
```

The application will start on the default Spring Boot port:

```text
http://localhost:8080
```

## Example Requests

### Create a User

```http
POST /api/user/save
Content-Type: application/json
```

```json
{
  "name": "John Doe",
  "username": "john",
  "password": "change-me"
}
```

### Create a Role

```http
POST /api/role/save
Content-Type: application/json
```

```json
{
  "name": "ROLE_USER"
}
```

### Assign a Role to a User

```http
POST /api/form/addtouser
Content-Type: application/json
```

```json
{
  "username": "john",
  "roleName": "ROLE_USER"
}
```

### Authenticate

```http
POST /api/login
```

Submit the `username` and `password` parameters to authenticate and receive JWT tokens.

### Refresh Token

```http
GET /api/token/refresh
Authorization: Bearer <refresh_token>
```

Returns a new access token and the existing refresh token.

## Security

The project demonstrates several Spring Security concepts:

- Stateless authentication
- Custom authentication filter
- Custom JWT authorization filter
- BCrypt password hashing
- Role-based access control
- JWT claims for user authorities

**This project is intended for educational and demonstration purposes. It is not production-ready.**

The current implementation uses hardcoded JWT signing secrets and simplified token handling. Additional security measures are required before production use, including externalized secrets, stronger token lifecycle management, improved exception handling, validation, and security testing.

## Background

This project was developed as a practical exercise in backend development using the Spring ecosystem, exploring authentication, authorization, user management, JWT, and relational persistence.

## License

See the repository for licensing information.

Assalamu'alaikum Nelson

<h3>warning!</h3>
[TODO]
    Do refactor on the code to make it more readable. 
    Write Unit Tests Treat the exceptions more elegantly

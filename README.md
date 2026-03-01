# Notes App — Spring Boot OAuth2 Microservices

## Architecture

```
┌──────────────────────────────────────────────────────────────────┐
│                          CLIENT                                  │
│                  (curl / Postman / Frontend)                     │
└──────────────────────────┬───────────────────────────────────────┘
                           │ All requests → port 8080
                           ▼
┌──────────────────────────────────────────────────────────────────┐
│               API GATEWAY  (Spring Cloud Gateway)   :8080       │
│                                                                  │
│  JWT Validation (ReactiveJwtDecoder from JWKS endpoint)         │
│  Routes:                                                         │
│    /auth/** ──────────────────────────────────► Auth Service     │
│    /notes/** ─── [JWT checked] ──────────────► Notes Service    │
│  Injects X-Auth-User-Id / X-Auth-Username headers               │
└──────────┬───────────────────────────────────────────────────────┘
           │                              │
           ▼                              ▼
┌────────────────────────┐    ┌──────────────────────────────────┐
│  AUTH SERVICE  :8081   │    │  NOTES SERVICE  :8082            │
│                        │    │                                  │
│  Spring OAuth2         │    │  Spring OAuth2 Resource Server   │
│  Authorization Server  │    │                                  │
│                        │    │  JwtDecoder — verifies RSA sig   │
│  POST /oauth2/token    │    │  JwtAuthenticationConverter      │
│  ← issues JWT (RS256)  │    │  maps "roles" claim → authorities│
│                        │    │                                  │
│  Signs with RSA        │    │  @PreAuthorize("hasAuthority(…)")│
│  Private Key           │    │  + Ownership checks in service   │
│                        │    │                                  │
│  GET /.well-known/     │    │  PostgreSQL (notes + shares)     │
│    jwks.json ──────────┼──► │  (public key used for verify)    │
│  (public key)          │    │                                  │
│  PostgreSQL (users)    │    │  HikariCP pool                   │
└────────────────────────┘    │  Async ThreadPoolTaskExecutor    │
                              └──────────────────────────────────┘
```

---

## Why Spring Authorization Server (not JJWT)?

| Feature | Spring Auth Server (RS256) | JJWT (HS256) |
|---|---|---|
| Key type | RSA asymmetric keypair | Shared HMAC secret |
| Resource server needs | Only public key (from JWKS) | Must know the secret |
| Token compromise | Rotate private key | All services must update secret |
| Standards | Full OAuth2 + OIDC | Raw JWT library |
| Token introspection | Built-in | Manual |
| Scope/consent | Built-in | Manual |

With RS256: the auth server holds the **private key** (signs tokens). All other services only need the **public key** (verify tokens) — fetched automatically from `/.well-known/jwks.json`.

---

## Services

| Service | Port | Description |
|---|---|---|
| API Gateway | 8080 | Single entry point, JWT validation, routing |
| Auth Service | 8081 | OAuth2 Authorization Server, user management |
| Notes Service | 8082 | Notes CRUD, role-based access, sharing |

---

## Role Model

| Role | Assigned | Permissions |
|---|---|---|
| `ROLE_NOTE_OWNER` | At registration (default) | Full CRUD on own notes, share/revoke |
| `ROLE_NOTE_VIEWER` | Dynamically (when shared) | Read-only on notes shared with them |

---

## Quick Start (Docker)

```bash
# Copy env file and fill in your values
cp .env.example .env

# Start all services
docker-compose up -d

# Watch logs
docker-compose logs -f
```

---

## Quick Start (Local Dev)

### Prerequisites
- Java 21, Maven 3.9+
- PostgreSQL running locally (or use Docker for DBs only)

```bash
# Start just the databases
docker-compose up -d auth-db notes-db

# Terminal 1: Auth Service
cd auth-service
mvn spring-boot:run

# Terminal 2: Notes Service
cd notes-service
mvn spring-boot:run

# Terminal 3: API Gateway
cd api-gateway
mvn spring-boot:run
```

---

## API Usage

### 1. Register

```bash
curl -X POST http://localhost:8080/auth/api/users/register \
  -H "Content-Type: application/json" \
  -d '{
    "username": "john_doe",
    "email": "john@example.com",
    "password": "S3cure!Pass",
    "fullName": "John Doe"
  }'
```

### 2. Get Access Token (Password Grant)

```bash
curl -X POST http://localhost:8081/oauth2/token \
  -H "Authorization: Basic $(echo -n 'notes-app:notes-app-secret' | base64)" \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=password&username=john_doe&password=S3cure!Pass&scope=openid%20notes:read%20notes:write"
```

Response:
```json
{
  "access_token": "eyJhbGciOiJSUzI1NiJ9...",
  "refresh_token": "...",
  "token_type": "Bearer",
  "expires_in": 900,
  "scope": "openid notes:read notes:write"
}
```

### 3. Create a Note

```bash
curl -X POST http://localhost:8080/notes/api/notes \
  -H "Authorization: Bearer <access_token>" \
  -H "Content-Type: application/json" \
  -d '{"title": "My Note", "content": "Hello world!", "shared": false}'
```

### 4. Share Note with Another User

```bash
curl -X POST http://localhost:8080/notes/api/notes/{noteId}/shares \
  -H "Authorization: Bearer <access_token>" \
  -H "Content-Type: application/json" \
  -d '{"targetUserId": "<viewer-uuid>", "targetUsername": "alice"}'
```

### 5. Refresh Token

```bash
curl -X POST http://localhost:8081/oauth2/token \
  -H "Authorization: Basic $(echo -n 'notes-app:notes-app-secret' | base64)" \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=refresh_token&refresh_token=<refresh_token>"
```

### 6. View Well-Known JWT Public Keys

```bash
curl http://localhost:8081/.well-known/jwks.json
```

---

## API Documentation (Swagger UI)

| Service | URL |
|---|---|
| Auth Service | http://localhost:8081/swagger-ui.html |
| Notes Service | http://localhost:8082/swagger-ui.html |

---

## JWT Token Anatomy

Decode at [jwt.io](https://jwt.io):

**Header:**
```json
{ "alg": "RS256", "kid": "<key-id>" }
```

**Payload:**
```json
{
  "sub":      "550e8400-...",           ← user UUID
  "username": "john_doe",              ← custom claim
  "roles":    ["ROLE_NOTE_OWNER"],     ← custom claim
  "iss":      "http://auth-service:8081",
  "iat":      1700000000,
  "exp":      1700000900,
  "scope":    "openid notes:read notes:write"
}
```

**Signature:** RSA SHA-256 — only the auth server can create this. Anyone with the public key can verify.

---

## Security Layers (Notes Service)

```
HTTP Request
    │
    ▼  Spring OAuth2 BearerTokenAuthenticationFilter
    │  → Extracts Bearer token
    │  → Validates RS256 signature (public key from JWKS)
    │  → Checks expiry, issuer, audience
    │  → 401 if any check fails
    │
    ▼  SecurityFilterChain.authorizeHttpRequests
    │  → All endpoints require authentication
    │  → 401 if not authenticated
    │
    ▼  JwtAuthenticationConverter
    │  → Maps "roles" claim → GrantedAuthority
    │  → Sets principal name from "username" claim
    │
    ▼  @PreAuthorize("hasAuthority('ROLE_NOTE_OWNER')")
    │  → Method-level role check
    │  → 403 if wrong role
    │
    ▼  Ownership check (service layer)
       → findByIdAndOwnerIdAndStatusNot(noteId, ownerId, DELETED)
       → 404 (not found) if not owner — avoids leaking existence
```

---

## Project Structure

```
notes-app/
├── docker-compose.yml
├── .env.example
├── auth-service/
│   ├── Dockerfile
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/notesapp/auth/
│       │   ├── config/
│       │   │   ├── AuthorizationServerConfig.java  ← OAuth2 AS config, RSA keys, client registration
│       │   │   ├── OpenApiConfig.java
│       │   │   └── DataInitializer.java (seed roles)
│       │   ├── controller/UserController.java
│       │   ├── dto/AuthDtos.java
│       │   ├── entity/{UserEntity, RoleEntity}.java
│       │   ├── enums/Role.java
│       │   ├── exception/GlobalExceptionHandler.java  ← RFC 7807 ProblemDetail
│       │   ├── repository/{UserRepository, RoleRepository}.java
│       │   ├── security/CustomUserDetailsService.java
│       │   └── service/UserService.java
│       └── resources/
│           ├── application.yml    ← All values from env vars
│           ├── schema.sql         ← PostgreSQL DDL
│           └── logback-spring.xml
├── notes-service/
│   ├── Dockerfile
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/notesapp/notes/
│       │   ├── config/
│       │   │   ├── SecurityConfig.java     ← OAuth2 Resource Server, JwtDecoder
│       │   │   ├── AsyncConfig.java        ← ThreadPoolTaskExecutor
│       │   │   └── OpenApiConfig.java
│       │   ├── controller/NoteController.java
│       │   ├── dto/NoteDtos.java
│       │   ├── entity/{NoteEntity, NoteShareEntity}.java
│       │   ├── enums/{Role, NoteStatus}.java
│       │   ├── exception/GlobalExceptionHandler.java
│       │   ├── repository/{NoteRepository, NoteShareRepository}.java
│       │   ├── security/AuthenticatedUser.java  ← JWT claim extractor
│       │   └── service/NoteService.java
│       └── resources/
│           ├── application.yml
│           ├── schema.sql
│           └── logback-spring.xml
└── api-gateway/
    ├── Dockerfile
    ├── pom.xml
    └── src/main/
        ├── java/com/notesapp/gateway/
        │   ├── ApiGatewayApplication.java
        │   ├── config/GatewaySecurityConfig.java  ← Reactive OAuth2 RS
        │   └── filter/AuthHeaderPropagationFilter.java
        └── resources/
            ├── application.yml    ← Routes + JWT issuer (env var)
            └── logback-spring.xml
```

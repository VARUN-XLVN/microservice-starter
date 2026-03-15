# sugarfit-template

A Spring Boot microservice starter we use as the base for new backend services at Sugarfit. Instead of copy-pasting boilerplate across repos every time, this gives you a working foundation with the decisions already made — MySQL, JPA, JWT auth (optional), circuit breakers, structured logging, and Docker support all wired up out of the box.

Stack: **Java 17 · Spring Boot 3.2 · MySQL 8 · Resilience4j · JJWT · Flyway · Swagger**

---

## Getting started

The easiest way to run locally is with the `local` profile, which uses an in-memory H2 database — no MySQL setup needed.

```bash
./mvnw spring-boot:run
```

That's it. The service starts on `http://localhost:8080` with JWT disabled and full debug logging on.

If you want to run against a real MySQL instance instead, use the `dev` profile:

```bash
export DB_URL=jdbc:mysql://localhost:3306/sugarfit_dev?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true
export DB_USER=sugarfit
export DB_PASSWORD=yourpassword

./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

You'll need to create the database first:

```sql
CREATE DATABASE sugarfit_dev CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

Flyway will run the migrations automatically on startup.

---

## Profiles

We have five profiles. Switch between them using `-Dspring-boot.run.profiles=<name>` or the `SPRING_PROFILES_ACTIVE` environment variable.

| Profile | Database | JWT | Log level | Use for |
|---|---|---|---|---|
| `local` | H2 in-memory | off | DEBUG | Running on your laptop, no DB setup |
| `dev` | MySQL `sugarfit_dev` | off | DEBUG | Shared dev server |
| `stg` | MySQL (env vars required) | on | INFO | Staging — mirrors production |
| `uat` | MySQL (env vars required) | on | DEBUG | UAT / QA testing |
| `production` | MySQL (env vars required) | on | WARN | Live traffic |

For `stg`, `uat`, and `production` you must supply `DB_URL`, `DB_USER`, `DB_PASSWORD`, and `JWT_SECRET` as environment variables. The app will fail fast at startup if they're missing.

---

## Running with Docker

The easiest option is Docker Compose, which starts both MySQL and the app together:

```bash
docker compose up --build
```

To tear it down and wipe the database volume:

```bash
docker compose down -v
```

If you already have MySQL running somewhere and just want to build and run the image:

```bash
docker build -t sugarfit-template:latest .

docker run -p 8080:8080 \
  -e DB_URL="jdbc:mysql://host.docker.internal:3306/sugarfit_dev?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true" \
  -e DB_USER=sugarfit \
  -e DB_PASSWORD=yourpassword \
  sugarfit-template:latest
```

The Docker image uses a non-root user and is JVM-tuned for containers (`-XX:+UseContainerSupport`, heap capped at 70% of the container's memory limit).

---

## API

### GET /health

Simple liveness check, no auth needed. Used by load balancers and container probes.

```bash
curl http://localhost:8080/health
```

```json
{ "status": "UP" }
```

### POST /example

The example endpoint — validates the request, writes it to the database, and returns the correlation ID.

```bash
curl -X POST http://localhost:8080/example \
  -H "Content-Type: application/json" \
  -H "X-Request-ID: my-trace-001" \
  -d '{"userId": "user-123", "value": 42}'
```

```json
{
  "status": "SUCCESS",
  "requestId": "my-trace-001"
}
```

If validation fails you get back a structured error rather than a stack trace:

```json
{
  "errorCode": "VALIDATION_ERROR",
  "message": "value must be at least 1",
  "requestId": "my-trace-001",
  "timestamp": "2026-03-15T10:00:00Z"
}
```

### Swagger UI

`http://localhost:8080/swagger-ui.html` — all endpoints documented, you can try them directly from the browser.

### Actuator

| Endpoint | What it shows |
|---|---|
| `/actuator/health` | DB connectivity, disk space, liveness |
| `/actuator/info` | App name, version from `pom.xml` |
| `/actuator/metrics` | JVM memory, HTTP request counts, HikariCP pool stats |

---

## How it's structured

Request flow from top to bottom:

```
CorrelationIdFilter     → reads or generates X-Request-ID, puts it in MDC
JwtAuthenticationFilter → validates Bearer token (skipped when JWT is disabled)
Controller              → @Valid on the request body, delegates to service
Service                 → business logic, wrapped in a Resilience4j circuit breaker
Repository              → JPQL queries only, no raw SQL
GlobalExceptionHandler  → catches everything, returns a consistent ErrorResponse
```

Package layout:

```
com.sugarfit.template/
├── config/       SecurityConfig, AppConfig (OpenAPI)
├── controller/   HealthController, ExampleController
├── dto/          ExampleRequest, ExampleResponse
├── entity/       ExampleRequestEntity
├── exception/    BusinessException, ErrorResponse, GlobalExceptionHandler
├── filter/       CorrelationIdFilter
├── health/       CustomHealthIndicator
├── repository/   ExampleRequestRepository
├── security/     JwtProperties, JwtUtil, JwtAuthenticationFilter
└── service/      ExampleService
```

---

## JWT auth

Off by default. Flip it on with one config change:

```yaml
security:
  jwt:
    enabled: true
    secret: ${JWT_SECRET}
    expiration-ms: 3600000
```

When enabled, every request needs `Authorization: Bearer <token>`. These paths are always public regardless:
- `/health`
- `/actuator/**`
- `/swagger-ui/**`
- `/v3/api-docs/**`

When disabled, every endpoint is open — which is fine for `local`/`dev` where you're behind nothing, or for internal services that sit behind an API gateway that handles auth.

For dev/testing you can generate a token directly from `JwtUtil.generateToken(userId)`.

---

## Error handling

Every error — validation, business, unexpected — comes back in the same shape:

```json
{
  "errorCode": "...",
  "message": "...",
  "requestId": "...",
  "timestamp": "..."
}
```

| What happened | HTTP | errorCode |
|---|---|---|
| `@Valid` constraint failed | 400 | `VALIDATION_ERROR` |
| Domain rule violated (`BusinessException`) | 422 | `BUSINESS_ERROR` |
| Anything else | 500 | `INTERNAL_SERVER_ERROR` |

Stack traces never leave the server. The full exception is logged with the `requestId` so you can correlate it in your log aggregator.

---

## Database

We use Flyway for schema migrations. The migration files live in `src/main/resources/db/migration/` and follow the `V{n}__{description}.sql` naming convention. They run automatically on startup.

To add a new migration, just drop a new file:

```
V2__add_status_column_to_example_requests.sql
```

All repository queries use JPQL with named parameters (`:userId` style). We don't write raw SQL — Hibernate handles the escaping and you don't have to think about injection.

---

## Circuit breaker

`ExampleService.process()` is wrapped with a Resilience4j circuit breaker. The idea is simple: if the downstream starts failing consistently, stop hammering it and return a fallback response instead.

```
         failure rate > 50%
CLOSED ──────────────────────► OPEN
  ▲                               │
  │       probe calls succeed     │  wait 30s
  └──── HALF-OPEN ◄───────────────┘
              │
              └─► probe calls fail → OPEN again
```

- **CLOSED** — normal, all calls go through
- **OPEN** — too many failures, calls short-circuit to `processFallback` immediately
- **HALF-OPEN** — after 30s the circuit lets a few probe calls through; if they succeed it closes again

The fallback returns `{ "status": "FALLBACK" }` so the caller gets a real response instead of a 500. Tune the thresholds in `application.yml` under `resilience4j.circuitbreaker.instances.exampleService`.

---

## Logging and request tracing

Every request gets a correlation ID. If the caller sends `X-Request-ID: abc-123` we use that; otherwise we generate one. It's stored in MDC so every log line for that request automatically includes it:

```
2026-03-15 10:00:00.001 [nio-8080-exec-1] INFO [abc-123] c.s.t.service.ExampleService - Processing request for userId=user-123 value=42
```

The same ID is written back in the `X-Request-ID` response header so the caller can tie their trace to ours.

---

## Configuration

All the knobs, with their environment variable overrides:

| Property | Env var | Default | Notes |
|---|---|---|---|
| `server.port` | `SERVER_PORT` | `8080` | |
| `spring.datasource.url` | `DB_URL` | H2 on local | Full JDBC URL |
| `spring.datasource.username` | `DB_USER` | `root` | |
| `spring.datasource.password` | `DB_PASSWORD` | *(empty)* | |
| `security.jwt.enabled` | `JWT_ENABLED` | `false` | |
| `security.jwt.secret` | `JWT_SECRET` | dev default | Must be 256+ bits in production |
| `security.jwt.expiration-ms` | `JWT_EXPIRATION_MS` | `3600000` | 1 hour |
| `spring.profiles.active` | `SPRING_PROFILES_ACTIVE` | `local` | |

---

## What's next

Things we'll add as the platform grows:

- **Distributed tracing** — Micrometer Tracing + Zipkin/Jaeger so you can follow a request across services
- **Service discovery** — Eureka or Consul for dynamic registration instead of hardcoded URLs
- **API gateway** — Spring Cloud Gateway for rate limiting, auth offload, and routing at the edge
- **Kubernetes manifests** — Deployment, Service, ConfigMap, HPA; readiness/liveness wired to `/actuator/health`
- **Kafka integration** — async event publishing for anything that doesn't need a synchronous response
- **Redis caching** — Spring Cache on hot read paths to take pressure off MySQL
- **Secrets manager** — HashiCorp Vault or AWS Secrets Manager instead of env vars for credentials
- **Per-tenant rate limiting** — Resilience4j RateLimiter keyed by user or tenant ID

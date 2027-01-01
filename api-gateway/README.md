# AXORA API Gateway

The API Gateway is the single HTTP entry point for the current AXORA backend. It is implemented with Spring Cloud Gateway Server WebMVC.

## Runtime

- Java: 21
- Spring Boot: 4.0.11
- Spring Cloud: 2025.1.6
- Local port: 8080
- Docker profile: `docker`

## Routes

| Route ID | Path predicate | Destination |
|---|---|---|
| `auth-service-auth` | `/api/v1/auth/**` | `http://localhost:8081` locally; `http://auth-service:8081` in Docker |
| `auth-service-users` | `/api/v1/users/**` | Auth Service |
| `gestion-service-organizations` | `/api/v1/organizations/**` | `http://localhost:8082` locally; `http://gestion-service:8082` in Docker |
| `auth-actuator` | `/auth/actuator/**` | Auth Service actuator route |
| `gestion-actuator` | `/gestion/actuator/**` | Gestion Service actuator route |

The Gateway forwards the original request paths. It does not currently define routes for Project, Chat, Meeting, or Notification services.

## Run locally

Start MariaDB, RabbitMQ, Auth Service, and Gestion Service first. Then:

```bash
./mvnw spring-boot:run
```

Gateway URL: `http://localhost:8080`.

The default local route configuration is in `src/main/resources/application.yml`.

## Run with Docker Compose

From the repository root, configure `.env` using `.env.example`, then run:

```bash
docker compose up --build -d
```

The root Compose file activates the `docker` profile. Docker-specific service hostnames are configured in `src/main/resources/application-docker.yml`.

## Quick checks

```bash
# Gateway health
curl http://localhost:8080/actuator/health

# Test routing to Auth Service (replace with valid request data)
curl -i -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"user@example.com","password":"YOUR_TEST_PASSWORD"}'

# Test routing to Gestion Service (requires a valid access token)
curl -i http://localhost:8080/api/v1/organizations \
  -H "Authorization: Bearer YOUR_ACCESS_TOKEN"
```

A response from the downstream service, including a validation or authentication error, confirms that the route is reachable. It does not by itself prove that the business operation succeeded.

## Configuration files

- `application.yml`: local development destinations (`localhost`).
- `application-docker.yml`: Docker network destinations (service names).
- `ApiGatewayApplication.java`: Spring Boot application entry point.

## Security notes

- Do not put credentials or signing keys in Gateway configuration.
- Authentication and business authorization remain enforced by the downstream services.
- Add CORS, rate limiting, timeouts, tracing, and centralized error handling as explicit requirements before exposing the Gateway publicly.

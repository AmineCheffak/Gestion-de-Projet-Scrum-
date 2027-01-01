# AXORA — Collaborative Scrum Management Platform

AXORA is a multi-tenant platform for Scrum project management and team collaboration. The repository currently contains the first backend foundation: authentication, organization management, and an API Gateway. The frontend and the remaining business services are planned.

> **Project status:** Backend foundation implemented. The React frontend and Project, Chat, Meeting, and Notification services are not yet implemented in this repository.

## Contents

- [Architecture and implementation status](#architecture-and-implementation-status)
- [Implemented services](#implemented-services)
- [Technology stack](#technology-stack)
- [Getting started](#getting-started)
- [API routes](#api-routes)
- [Testing](#testing)
- [Security](#security)
- [Repository structure](#repository-structure)
- [Detailed documentation](#detailed-documentation)

## Architecture and implementation status

### Implemented now

| Component | Technology | Local port | Status |
|---|---|---:|---|
| API Gateway | Spring Cloud Gateway Server WebMVC | 8080 | Implemented |
| Auth Service | Java 21, Spring Boot | 8081 | Implemented |
| Gestion Service | Java 21, Spring Boot | 8082 | Implemented |
| Auth database | MariaDB 11.4 | 3306 | Configured in Docker Compose |
| Gestion database | MariaDB 11.4 | 3306 | Configured in Docker Compose |
| Message broker | RabbitMQ 4 Management | 5672 / 15672 | Configured in Docker Compose |

### Planned

- React + TypeScript frontend
- Project Service: projects, Product Backlog, Sprints, tasks, and project membership
- Chat Service: channels, messaging, and real-time communication
- Meeting Service: meetings, audio/video, and screen sharing
- Notification Service
- Redis caching, object storage, email delivery, and production reverse-proxy configuration

The target architecture may evolve. A component listed as planned should not be considered implemented or production-ready.

### Current request flow

```mermaid
flowchart LR
    FE[React frontend - planned] --> GW[API Gateway :8080]
    GW --> AUTH[Auth Service :8081]
    GW --> GEST[Gestion Service :8082]
    AUTH --> ADB[(Auth DB - MariaDB)]
    GEST --> GDB[(Gestion DB - MariaDB)]
    AUTH -. UserRegisteredEvent .-> MQ[RabbitMQ]
    MQ -. consumes event .-> GEST
```

Each microservice owns its database. Cross-service communication uses HTTP APIs or asynchronous events; services must not access another service's database directly.

## Implemented services

### Auth Service

Responsibilities:
- User registration and login
- JWT access-token issuance using RSA (RS256)
- Refresh-token rotation and revocation
- TOTP two-factor authentication
- User profile and role management
- Publishing `UserRegisteredEvent` to RabbitMQ

Documentation: [Auth Service README](auth-service/README.md).

### Gestion Service

Responsibilities:
- Organization CRUD
- Organization membership and roles (`OWNER`, `ADMIN`, `MEMBER`)
- Secure organization invitations
- JWT validation using the Auth Service public key
- Organization-level authorization
- Consuming `UserRegisteredEvent` from RabbitMQ

Documentation: [Gestion Service README](gestion-service/README.md).

### API Gateway

The Gateway is the frontend entry point and routes requests to the implemented backend services. See [API Gateway documentation](api-gateway/README.md).

## Technology stack

| Layer | Current implementation | Planned / future options |
|---|---|---|
| Language | Java 21 | TypeScript |
| Backend | Spring Boot 4.0.11 | Express.js for selected services |
| API Gateway | Spring Cloud Gateway Server WebMVC | — |
| Persistence | MariaDB 11.4, Spring Data JPA | PostgreSQL may be evaluated later |
| Messaging | RabbitMQ 4 | — |
| Frontend | — | React, TypeScript |
| Cache | — | Redis |
| Real-time | — | Socket.IO |
| Audio/video | — | WebRTC / LiveKit |
| Containers | Docker, Docker Compose | — |
| CI | GitHub Actions workflow | Extend as services are added |

## Getting started

### Prerequisites

- Docker Engine
- Docker Compose plugin
- Git

For running services outside Docker:
- Java 21+
- Maven 3.9+
- MariaDB 11.4+
- RabbitMQ 4+

### 1. Clone the repository

```bash
git clone https://github.com/AmineCheffak/Gestion-de-Projet-Scrum-.git
cd Gestion-de-Projet-Scrum-
```

### 2. Configure environment variables

```bash
cp .env.example .env
```

Edit `.env` and set strong, unique values for every password. Do not commit the real `.env` file.

### 3. Build and start the backend

```bash
docker compose up --build -d
```

Check container status:

```bash
docker compose ps
```

Follow logs:

```bash
docker compose logs -f api-gateway auth-service gestion-service
```

Stop containers without deleting persistent database volumes:

```bash
docker compose down
```

To remove database data as well requires an explicit volume deletion; do not do that unless you intend to reset your local databases.

## API routes

The Gateway listens on `http://localhost:8080`.

| Method | Gateway path | Destination |
|---|---|---|
| POST | `/api/v1/auth/register` | Auth Service |
| POST | `/api/v1/auth/login` | Auth Service |
| POST | `/api/v1/auth/refresh` | Auth Service |
| POST | `/api/v1/auth/logout` | Auth Service |
| POST | `/api/v1/auth/2fa/verify` | Auth Service |
| ANY | `/api/v1/users/**` | Auth Service | User profile and administration |
| ANY | `/api/v1/organizations/**` | Gestion Service | Organizations, memberships, invitations |

The route table reflects the current Gateway configuration. Endpoints for planned services are not available yet.

Example login request:

```bash
curl -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"user@example.com","password":"YOUR_TEST_PASSWORD"}'
```

Use the access token returned by Auth Service for protected endpoints:

```bash
curl http://localhost:8080/api/v1/organizations \
  -H "Authorization: Bearer YOUR_ACCESS_TOKEN"
```

## Testing

Run each service's test suite:

```bash
cd auth-service
./mvnw test
```

```bash
cd gestion-service
./mvnw test
```

```bash
cd api-gateway
./mvnw test
```

Or, with Maven installed, run the multi-module build from the repository root:

```bash
mvn test
```

## Security

- Store credentials in an untracked local `.env` file or a secret manager.
- Never commit private RSA keys, access tokens, passwords, or production secrets.
- The Auth Service private signing key must be provisioned locally and kept out of Git.
- The Gestion Service uses the corresponding public key to validate JWT signatures.
- Refresh tokens and invitation tokens are stored as hashes.
- Services must enforce business authorization and tenant isolation; Gateway routing alone is not authorization.
- Use unique, strong credentials outside local development.

## Repository structure

```text
.
├── .github/workflows/       # CI workflow
├── api-gateway/             # Spring Cloud Gateway
├── auth-service/            # Authentication and user identity
├── gestion-service/         # Organizations, memberships, invitations
├── docs/
│   ├── architecture/        # System design
│   ├── merice/              # MCD / MLD data models
│   └── uml/                 # UML diagrams and sequences
├── ui-ux/                   # UI/UX design export
├── docker-compose.yaml      # Local backend infrastructure and services
├── init-mariadb.sh          # Database/user initialization
├── pom.xml                  # Maven aggregator
└── README.md
```

## Detailed documentation

- [System design and target architecture](docs/architecture/system-design.md)
- [UML documentation](docs/uml/README.md)
- [MCD documentation](docs/merice/README.md)
- [MLD documentation](docs/merice/mld/README.md)
- [Auth Service API and implementation](auth-service/README.md)
- [Gestion Service API and implementation](gestion-service/README.md)
- [API Gateway routes and configuration](api-gateway/README.md)
- [UI/UX design export](ui-ux/README.md)

## Event contract

The Auth Service publishes `UserRegisteredEvent` to RabbitMQ:

- Exchange: `axora.user.exchange`
- Routing key: `user.registered`
- Gestion queue: `gestion.user.registered.queue`
- Payload fields: `userId`, `email`, `firstName`, `lastName`, `createdAt`

## Contributing

1. Keep service boundaries and data ownership clear.
2. Add or update tests when changing business behavior.
3. Keep documentation aligned with the code that is actually present.
4. Never commit secrets or private keys.
5. Mark unfinished components as planned rather than implemented.

## License

Proprietary — AXORA Platform.

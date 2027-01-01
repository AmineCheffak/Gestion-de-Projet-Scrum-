# Axora — Collaborative Scrum Management Platform

**Multi-tenant platform for Scrum project management and team communication.**

## Documentation

- [System Design & Architecture](docs/architecture/system-design.md)
- [UML — Domain Model](docs/uml/README.md)
- [Data Model Design — MLD per Microservice](docs/uml/mld/README.md)
- [Requirements Specification](https://drive.google.com/file/d/1SP3YmWVShG3mvG9OU1dONClCHTFv7QXZ/view?usp=drive_link)

## Functional Scope

Organization & workspace management, users & permissions, projects, Product Backlog, Sprints, tasks, invitations, messaging, channels, audio/video calls, screen sharing, and notifications.

## Target Architecture

Polyglot microservices architecture: **Spring Boot / Java** and **Express.js / Node.js**, with **Spring Cloud Gateway** as API Gateway. Complementary stack: PostgreSQL, Redis, RabbitMQ, Socket.IO, WebRTC/LiveKit, MinIO, SMTP, Nginx, Docker Compose, and GitHub Actions.

> **Current Repository State**: Auth Service and Gestion Service implemented with full JWT integration, organization-level authorization, and RabbitMQ event communication. Other services in design phase.

## Architecture Overview

```mermaid
%%{init: {'theme':'dark','themeVariables': {'background':'#0d1117','primaryColor':'#161b22','primaryTextColor':'#e6edf3','primaryBorderColor':'#8b949e','lineColor':'#8b949e','secondaryColor':'#21262d','secondaryTextColor':'#e6edf3','secondaryBorderColor':'#8b949e','tertiaryColor':'#161b22','tertiaryTextColor':'#e6edf3','tertiaryBorderColor':'#8b949e','mainBkg':'#161b22','nodeBorder':'#8b949e','clusterBkg':'#111820','clusterBorder':'#8b949e','edgeLabelBackground':'#21262d','fontFamily':'Inter, Segoe UI, sans-serif'}}}%%
flowchart LR
  FE[React + TypeScript] --> GW[Spring Cloud Gateway]
  GW <--> REDIS[(Redis Cache)]
  GW --> AUTH[Auth Service\nSpring Boot :8081]
  GW --> GEST[Gestion Service\nSpring Boot :8082]
  GW --> PROJ[Project Service\nSpring Boot]
  GW --> CHAT[Chat Service\nExpress.js]
  GW --> MEET[Meeting Service\nSpring Boot]
  GW --> NOTIF[Notification Service\nSpring Boot]
  AUTH --> DB1[(Auth DB\nMariaDB)]
  GEST --> DB2[(Gestion DB\nMariaDB)]
  PROJ --> DB3[(Project DB)]
  CHAT --> DB4[(Chat DB)]
  MEET --> DB5[(Meeting DB)]
  NOTIF --> DB6[(Notification DB)]
  AUTH -. events .-> MQ[RabbitMQ]
  GEST -. events .-> MQ
  PROJ -. events .-> MQ
  CHAT -. events .-> MQ
  MQ -. consume .-> NOTIF
```

## Implemented Services

### Auth Service (Port 8081)
**Status**: ✅ **Fully Implemented & Tested**

- User registration, authentication, profile management
- JWT (RS256) with RSA asymmetric keys
- Two-Factor Authentication (TOTP)
- Refresh token rotation & revocation
- Global roles: USER, ADMIN, COMPANY_ADMIN
- Publishes `UserRegisteredEvent` to RabbitMQ
- 93 tests passing

[Auth Service Documentation](auth-service/README.md)

### Gestion Service (Port 8082)
**Status**: ✅ **Fully Implemented & Tested**

- Organization CRUD with ownership hierarchy
- Membership management (OWNER, ADMIN, MEMBER roles)
- Secure invitation system (cryptographic tokens, SHA-256 hashing)
- JWT validation using Auth Service's public key
- Organization-level authorization with global admin bypass
- Consumes `UserRegisteredEvent` from RabbitMQ
- Tests passing

[Gestion Service Documentation](gestion-service/README.md)

## Tech Stack

| Layer | Technologies |
|-------|--------------|
| Frontend | React, TypeScript (planned) |
| API Gateway | Spring Cloud Gateway, WebFlux (planned) |
| Microservices (Java) | Spring Boot 4.0.11, Spring Security 6, Spring Data JPA/Hibernate |
| Microservices (Node.js) | Express.js (planned) |
| Database | MariaDB 11+ (PostgreSQL planned for production) |
| Cache | Redis (planned) |
| Message Broker | RabbitMQ 3.12+ |
| Real-time Chat | Socket.IO (planned) |
| Audio/Video | WebRTC, LiveKit (planned) |
| File Storage | MinIO (planned) |
| Email | SMTP (Spring Mail) |
| Reverse Proxy | Nginx (planned) |
| Containerization | Docker, Docker Compose |
| CI/CD | GitHub Actions |

## Core Principles

- **Data Ownership**: Each microservice owns its data; no cross-database foreign keys
- **Sync vs Async**: Synchronous calls via internal APIs; asynchronous events via RabbitMQ
- **Caching**: Redis for cache/rate limiting; database remains source of truth
- **Multi-tenancy**: Private responses never cached without tenant/user key + authorization check
- **Authorization**: Every service validates business permissions and tenant isolation

## Getting Started

### Prerequisites

- Java 21+
- Maven 3.9+
- MariaDB 11+
- RabbitMQ 3.12+

### Quick Start

```bash
# 1. Start MariaDB and RabbitMQ (via Docker Compose or locally)

# 2. Create databases
# Auth DB
mysql -u root -p -e "CREATE DATABASE auth_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'auth_user'@'%' IDENTIFIED BY 'auth_user123456789';
GRANT ALL PRIVILEGES ON auth_db.* TO 'auth_user'@'%'; FLUSH PRIVILEGES;"

# Gestion DB
mysql -u root -p -e "CREATE DATABASE gestion_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'gestion_user'@'%' IDENTIFIED BY 'gestion_user123!';
GRANT ALL PRIVILEGES ON gestion_db.* TO 'gestion_user'@'%'; FLUSH PRIVILEGES;"

# 3. Configure RabbitMQ
rabbitmqctl add_user axora axora123
rabbitmqctl set_user_tags axora administrator
rabbitmqctl set_permissions -p / axora ".*" ".*" ".*"

# 4. Build and run Auth Service
cd auth-service
./mvnw spring-boot:run

# 5. Build and run Gestion Service (in another terminal)
cd gestion-service
./mvnw spring-boot:run
```

### Verify Installation

```bash
# Auth Service health
curl http://localhost:8081/actuator/health

# Gestion Service health
curl http://localhost:8082/actuator/health

# Register a user (Auth Service)
curl -X POST http://localhost:8081/api/v1/auth/register \
  -H "Content-Type: application/json" \
  -d '{"firstName":"John","lastName":"Doe","email":"john@example.com","password":"password123"}'

# Login to get JWT
curl -X POST http://localhost:8081/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"john@example.com","password":"password123"}'

# Use JWT to create organization (Gestion Service)
curl -X POST http://localhost:8082/api/v1/organizations \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <access_token>" \
  -d '{"name":"Acme Corp","type":"COMPANY","contactEmail":"admin@acme.com"}'
```

## Testing

```bash
# Auth Service tests (93 tests)
cd auth-service && ./mvnw test

# Gestion Service tests
cd gestion-service && ./mvnw test

# All services
./mvnw test -pl auth-service,gestion-service
```

## Security

- **No hardcoded secrets**: All credentials via environment variables
- **RSA Keys**: Asymmetric JWT signing (RS256); private key only in Auth Service
- **Token Validation**: Gestion Service validates issuer, token_type, expiration, signature
- **Refresh Tokens**: SHA-256 hashed in database, rotatable, revocable
- **Invitation Tokens**: 256-bit secure random, SHA-256 hashed, 24h expiry
- **2FA Secrets**: Encrypted storage

## Project Structure

```
repo-temp/
├── auth-service/           # Authentication & Authorization
│   ├── src/main/java/com/axora/auth/
│   └── README.md
├── gestion-service/        # Organization, Membership, Invitation
│   ├── src/main/java/com/axora/gestion/
│   └── README.md
├── project-service/        # Project, Sprint, Task (planned)
├── chat-service/           # Real-time messaging (planned)
├── meeting-service/        # Audio/Video calls (planned)
├── notification-service/   # Notifications (planned)
├── api-gateway/            # Spring Cloud Gateway (planned)
├── docker-compose.yml      # Infrastructure (planned)
└── README.md
```

## API Documentation

- [Auth Service API](auth-service/README.md#api-endpoints)
- [Gestion Service API](gestion-service/README.md#api-endpoints)

## Event Contracts

### UserRegisteredEvent
- **Exchange**: `axora.user.exchange`
- **Routing Key**: `user.registered`
- **Queue (Gestion)**: `gestion.user.registered.queue`
- **Payload**: `userId`, `email`, `firstName`, `lastName`, `createdAt`

## Contributing

1. Follow Spring Boot and Java best practices
- Maintain test coverage (>80%)
- No direct database access between services
- Use events for cross-service communication
- Never commit secrets or real credentials

## License

Proprietary — Axora Platform
# Axora Gestion Service

Organization, Membership, and Invitation management microservice for the Axora platform. Handles multi-tenant organization structures with role-based access control, secure invitation system, and JWT-based authentication.

## Features

- **Organization Management**: Create, read, update, delete organizations
- **Membership Management**: Add/remove members, update roles (OWNER, ADMIN, MEMBER)
- **Secure Invitations**: Cryptographically secure token generation (256-bit), SHA-256 hashed storage, 24-hour expiration
- **JWT Authentication**: Validates tokens issued by Auth Service using RSA public key
- **Organization-Level Authorization**: Membership validation, role-based permissions, global admin bypass
- **Event Consumption**: Consumes `UserRegisteredEvent` from Auth Service via RabbitMQ

## Architecture

```
┌─────────────────┐     ┌─────────────────┐     ┌─────────────────┐
│   Client App    │────▶│ Gestion Service │◀───▶│   RabbitMQ      │
│  (Port 8082)    │     │  (Spring Boot)  │     │   (Events)      │
└─────────────────┘     └────────┬────────┘     └─────────────────┘
                                 │
                    ┌────────────┴────────────┐
                    │                         │
            ┌───────▼───────┐         ┌───────▼───────┐
            │   MariaDB     │         │  Auth Service │
            │ (gestion_db)  │         │  (JWT Keys)   │
            └───────────────┘         └───────────────┘
```

## Tech Stack

- **Framework**: Spring Boot 4.0.11
- **Language**: Java 21
- **Security**: Spring Security (version managed by Spring Boot), OAuth2 Resource Server (JWT validation)
- **Database**: MariaDB with Spring Data JPA / Hibernate
- **Messaging**: RabbitMQ with Spring AMQP
- **Build**: Maven

## Configuration

### Environment Variables

| Variable | Default | Description |
|----------|---------|-------------|
| `DB_URL` | `jdbc:mariadb://localhost:3306/gestion_db` | Database connection URL |
| `DB_USERNAME` | Required; no default | Database username |
| `DB_PASSWORD` | `Required; no default` | Database password |
| `SPRING_RABBITMQ_HOST` | `localhost` | RabbitMQ host |
| `SPRING_RABBITMQ_PORT` | `5672` | RabbitMQ port |
| `SPRING_RABBITMQ_USERNAME` | Required; no default | RabbitMQ username |
| `SPRING_RABBITMQ_PASSWORD` | `Required; no default` | RabbitMQ password |

### RSA Public Key

The service uses Auth Service's public key for JWT validation. Located at `src/main/resources/keys/public.pem` (must match Auth Service's public key).

## API Endpoints

### Organizations

| Method | Endpoint | Description | Auth | Authorization |
|--------|----------|-------------|------|---------------|
| POST | `/api/v1/organizations` | Create organization | JWT | Any authenticated user |
| GET | `/api/v1/organizations` | List user's organizations | JWT | Member of organization |
| GET | `/api/v1/organizations/{id}` | Get organization | JWT | Member of organization |
| PUT | `/api/v1/organizations/{id}` | Update organization | JWT | OWNER of organization |
| DELETE | `/api/v1/organizations/{id}` | Delete organization | JWT | OWNER of organization |

### Memberships

| Method | Endpoint | Description | Auth | Authorization |
|--------|----------|-------------|------|---------------|
| POST | `/api/v1/organizations/{orgId}/members` | Add member | JWT | OWNER or ADMIN of org |
| GET | `/api/v1/organizations/{orgId}/members` | List members | JWT | Member of organization |
| PATCH | `/api/v1/organizations/{organizationId}/members/{membershipId}/role?role=ADMIN` | Update member role | JWT | Authorization checked by the service |
| DELETE | `/api/v1/organizations/{orgId}/members/{id}` | Remove member | JWT | OWNER or ADMIN of org |

### Invitations

| Method | Endpoint | Description | Auth | Authorization |
|--------|----------|-------------|------|---------------|
| POST | `/api/v1/organizations/{orgId}/invitations` | Create invitation | JWT | OWNER or ADMIN of org |
| GET | `/api/v1/organizations/{orgId}/invitations` | List invitations | JWT | Member of organization |
| POST | `/api/v1/organizations/{orgId}/invitations/accept` | Accept invitation | **None** (token-based) | Valid invitation token |
| PATCH | `/api/v1/organizations/{orgId}/invitations/{id}/cancel` | Cancel invitation | JWT | OWNER or ADMIN of org |

## Authorization Model

### Global Roles (from Auth Service JWT)

| Role | Description | Organization Bypass |
|------|-------------|---------------------|
| `ADMIN` | Platform administrator | ✅ Full access to all orgs |
| `COMPANY_ADMIN` | Company administrator | ✅ Full access to all orgs |
| `USER` | Regular user | ❌ Requires membership |

### Organization Roles

| Role | Permissions |
|------|-------------|
| `OWNER` | Full organization control, manage members/invitations, delete org |
| `ADMIN` | Manage members/invitations, update org settings |
| `MEMBER` | Read access to org, members, invitations |

### Authorization Rules

1. **Global admins (ADMIN, COMPANY_ADMIN)** bypass all organization-level checks
2. **Organization access requires membership** (except public invitation acceptance)
3. **Member management** (add/remove/update role) requires OWNER or ADMIN
4. **Organization management** (update/delete) requires OWNER
5. **Invitation management** (create/cancel) requires OWNER or ADMIN

## Invitation System

### Security Features

- **Token Generation**: 32 bytes (256 bits) from `SecureRandom`
- **Token Encoding**: Base64 URL-safe, no padding
- **Token Storage**: SHA-256 hash, Base64 URL-safe encoded
- **Expiration**: 24 hours from creation
- **Status States**: PENDING, ACCEPTED, EXPIRED, CANCELLED

### Acceptance Flow

1. Invitation created → token returned in response (plain text, one-time)
2. User receives token via email/external channel
3. User calls `POST /api/v1/organizations/{orgId}/invitations/accept?token=<token>`
4. Service validates token hash, checks expiration/status
5. On success: invitation marked ACCEPTED, membership created automatically

## Running Locally

For the complete local stack, use the root-level Docker Compose configuration described in the [main README](../README.md). Copy the root `.env.example` to `.env` and provide your own credentials before starting the stack.

### Prerequisites

- Java 21+
- Maven 3.9+
- MariaDB 11.4+
- RabbitMQ 4+
- Auth Service running (for JWT validation)

### Database Setup

```sql
CREATE DATABASE gestion_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'gestion_user'@'%' IDENTIFIED BY 'CHANGE_ME_GESTION_PASSWORD';
GRANT ALL PRIVILEGES ON gestion_db.* TO 'gestion_user'@'%';
FLUSH PRIVILEGES;
```

### RabbitMQ Setup

```bash
# Same as Auth Service - uses same connection
rabbitmqctl add_user axora CHANGE_ME_RABBITMQ_PASSWORD
rabbitmqctl set_user_tags axora administrator
rabbitmqctl set_permissions -p / axora ".*" ".*" ".*"
```

### Build and Run

```bash
# Build
./mvnw clean package -DskipTests

# Run tests
./mvnw test

# Run application
./mvnw spring-boot:run
```

Service starts on `http://localhost:8082`

## Testing

```bash
# Run all tests
./mvnw test

# Run with coverage
./mvnw test jacoco:report
```

## Event Consumption

### UserRegisteredEvent

Consumed from queue `gestion.user.registered.queue` bound to exchange `axora.user.exchange` with routing key `user.registered`.

```json
{
  "userId": "uuid",
  "email": "user@example.com",
  "firstName": "John",
  "lastName": "Doe",
  "createdAt": "2024-01-15T10:30:00Z"
}
```

Current implementation logs the event. Future enhancement: auto-create default organization/membership for new users.

## Security Notes

- All endpoints (except `/actuator/**` and invitation acceptance) require valid JWT
- JWT validated for: issuer (`axora-auth`), token_type (`access`), expiration, signature
- User ID extracted from JWT subject claim (UUID)
- Organization membership checked via database before authorizing operations
- Global admins bypass organization membership checks
- Invitation tokens cryptographically secure, hashed before storage

## Project Structure

```
src/main/java/com/axora/gestion/
├── config/           # Security, JWT, RabbitMQ configuration
├── consumer/         # RabbitMQ event consumers
├── controller/       # REST endpoints
├── dto/              # Data Transfer Objects
├── entity/           # JPA entities
├── event/            # Domain events (shared with Auth)
├── repository/       # Spring Data repositories
├── response/         # Standardized API responses
├── service/          # Business logic
└── GestionServiceApplication.java
```

## Database Schema

### Organizations

```sql
organizations (
    id UUID PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    type VARCHAR(50),
    address TEXT,
    contact_email VARCHAR(255),
    phone VARCHAR(50),
    created_at TIMESTAMP,
    updated_at TIMESTAMP
)
```

### Memberships

```sql
memberships (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,           -- References Auth Service user
    organization_id UUID NOT NULL,
    role VARCHAR(20) NOT NULL,       -- OWNER, ADMIN, MEMBER
    status VARCHAR(20) DEFAULT 'ACTIVE',
    joined_at TIMESTAMP,
    created_at TIMESTAMP,
    UNIQUE(user_id, organization_id)
)
```

### Invitations

```sql
invitations (
    id UUID PRIMARY KEY,
    organization_id UUID NOT NULL,
    invited_by_user_id UUID NOT NULL,
    email VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL,
    token_hash VARCHAR(88) NOT NULL, -- SHA-256, Base64 URL-safe
    status VARCHAR(20) DEFAULT 'PENDING',
    expires_at TIMESTAMP NOT NULL,
    accepted_at TIMESTAMP,
    created_at TIMESTAMP,
    UNIQUE(token_hash)
)
```

## Related Services

- **Auth Service**: Issues JWT tokens, publishes UserRegisteredEvent
- **Project Service**: Will use organization membership for project access control
- **Notification Service**: Will consume events for email/in-app notifications
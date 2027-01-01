# Axora Auth Service

Authentication and Authorization microservice for the Axora platform. Provides user management, JWT-based authentication with RSA asymmetric keys, two-factor authentication (TOTP), and token refresh capabilities.

## Features

- **User Registration & Management**: Create, read, update, delete users with role-based access control
- **JWT Authentication**: RSA (RS256) asymmetric signing with access tokens (15 min) and refresh tokens (7 days)
- **Two-Factor Authentication (2FA)**: TOTP-based 2FA with challenge/response flow
- **Token Management**: Refresh token rotation, revocation, and logout-all capability
- **Event Publishing**: Publishes `UserRegisteredEvent` to RabbitMQ for inter-service communication
- **Global Roles**: USER, ADMIN, COMPANY_ADMIN

## Architecture

```
┌─────────────────┐     ┌─────────────────┐     ┌─────────────────┐
│   Client App    │────▶│  Auth Service   │────▶│   RabbitMQ      │
│  (Port 8081)    │     │  (Spring Boot)  │     │   (Events)      │
└─────────────────┘     └─────────────────┘     └────────┬────────┘
                                                         │
                              ┌─────────────────┐        │
                              │   MariaDB       │◀───────┘
                              │   (auth_db)     │
                              └─────────────────┘
```

## Tech Stack

- **Framework**: Spring Boot 4.0.11
- **Language**: Java 21
- **Security**: Spring Security (version managed by Spring Boot), OAuth2 Resource Server, Spring Authorization Server
- **Database**: MariaDB with Spring Data JPA / Hibernate
- **Messaging**: RabbitMQ with Spring AMQP
- **Build**: Maven

## Configuration

### Environment Variables

| Variable | Default | Description |
|----------|---------|-------------|
| `DB_URL` | `jdbc:mariadb://localhost:3306/auth_db` | Database connection URL |
| `DB_USERNAME` | Required; no default | Database username |
| `DB_PASSWORD` | `Required; no default` | Database password |
| `SPRING_RABBITMQ_HOST` | `localhost` | RabbitMQ host |
| `SPRING_RABBITMQ_PORT` | `5672` | RabbitMQ port |
| `SPRING_RABBITMQ_USERNAME` | Required; no default | RabbitMQ username |
| `SPRING_RABBITMQ_PASSWORD` | `Required; no default` | RabbitMQ password |


### RSA Keys

The JWT refresh-token lifetime is currently configured in `application.yaml` (604800 seconds, or 7 days).

Keys are located in `src/main/resources/keys/`:
- `private.pem` - local PKCS#8 signing key; provision it securely and keep it out of Git.
- `public.pem` - X.509 verification key shared with services that validate Auth Service tokens.

**Important:** The private key is intentionally not stored in this public repository. Never commit private keys or production secrets.

## API Endpoints

### Authentication

| Method | Endpoint | Description | Auth |
|--------|----------|-------------|------|
| POST | `/api/v1/auth/register` | Register new user | Public |
| POST | `/api/v1/auth/login` | User login | Public |
| POST | `/api/v1/auth/2fa/verify` | Verify 2FA challenge | Challenge token |
| POST | `/api/v1/auth/refresh` | Refresh access token | Refresh token |
| POST | `/api/v1/auth/logout` | Revoke refresh token | Refresh token |
| POST | `/api/v1/auth/logout/all` | Revoke all user tokens | JWT (access) |

### User Management

| Method | Endpoint | Description | Auth |
|--------|----------|-------------|------|
| GET | `/api/v1/users/me` | Get current user profile | JWT |
| GET | `/api/v1/users` | List all users | JWT (Admin) |
| POST | `/api/v1/users` | Create user | JWT (see service security rules) |
| PUT | `/api/v1/users/{id}` | Update user | JWT (own/Admin) |
| DELETE | `/api/v1/users/{id}` | Delete user | JWT (Admin) |
| GET | `/api/v1/users/{id}` | Get user by ID | JWT (own/Admin) |

## JWT Token Structure

### Access Token Claims

```json
{
  "iss": "axora-auth",
  "sub": "<user-uuid>",
  "email": "user@example.com",
  "role": "USER|ADMIN|COMPANY_ADMIN",
  "token_type": "access",
  "iat": <issued-at>,
  "exp": <expires-at>
}
```

### Challenge Token Claims (for 2FA)

```json
{
  "iss": "axora-auth",
  "sub": "<user-uuid>",
  "purpose": "2fa_challenge",
  "token_type": "challenge",
  "iat": <issued-at>,
  "exp": <expires-at> (5 min)
}
```

## Running Locally

For the complete local stack, use the root-level Docker Compose configuration described in the [main README](../README.md). Copy `.env.example` to `.env` at the repository root and provide your own credentials before starting the stack.

### Prerequisites

- Java 21+
- Maven 3.9+
- MariaDB 11.4+
- RabbitMQ 4+

### Database Setup

```sql
CREATE DATABASE auth_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'auth_user'@'%' IDENTIFIED BY 'CHANGE_ME_AUTH_PASSWORD';
GRANT ALL PRIVILEGES ON auth_db.* TO 'auth_user'@'%';
FLUSH PRIVILEGES;
```

### RabbitMQ Setup

```bash
# Create user and vhost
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

Service starts on `http://localhost:8081`

## Testing

```bash
# Run all tests
./mvnw test

# Run specific test class
./mvnw test -Dtest=AuthServiceTest

# Run with coverage
./mvnw test jacoco:report
```

## Event Publishing

### UserRegisteredEvent

Published to exchange `axora.user.exchange` with routing key `user.registered` when a user registers.

```json
{
  "userId": "uuid",
  "email": "user@example.com",
  "firstName": "John",
  "lastName": "Doe",
  "createdAt": "2024-01-15T10:30:00Z"
}
```

Consumed by Gestion Service for organization membership initialization.

## Security Notes

- All passwords are BCrypt hashed (cost factor 10)
- JWT tokens signed with RSA-2048 (RS256)
- Refresh tokens stored as SHA-256 hashes in database
- 2FA secrets stored encrypted
- CSRF disabled for stateless REST API
- CORS configured for frontend origin

## Project Structure

```
src/main/java/com/axora/auth/
├── config/           # Security, JWT, RabbitMQ configuration
├── controller/       # REST endpoints
├── dto/              # Data Transfer Objects
├── entity/           # JPA entities
├── event/            # Domain events
├── repository/       # Spring Data repositories
├── response/         # Standardized API responses
├── service/          # Business logic
└── AuthServiceApplication.java
```

## Related Services

- **Gestion Service**: Consumes UserRegisteredEvent, uses Auth Service's public key for JWT validation
- **Project Service**: Will consume UserRegisteredEvent for project membership
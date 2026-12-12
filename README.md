# Feature Phone Gateway

**Modern digital services. Classic mobile phones.**

<p align="center">
  <img src="docs/images/nokia-prototype.jpg" width="400" alt="Feature Phone Gateway running on Nokia 105 4G">
</p>

<p align="center">
  Real hardware prototype running on a Nokia 105 4G.
</p>

![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4-green)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-17-blue)
![TDLib](https://img.shields.io/badge/Telegram-TDLib-blue)
![Status](https://img.shields.io/badge/Status-Active%20Development-yellow)

## Project Overview

Feature Phone Gateway is a backend-driven platform designed to bring
modern digital services to traditional feature phones.

The project explores an alternative to smartphone dependency:
accessing essential digital services through a lightweight,
server-rendered interface optimized for devices with limited
hardware resources and browser capabilities.

The main idea is to move complex application logic, external API
integrations, data processing, and session management to the server,
while keeping the client interface as simple as possible.

The first target device is the Nokia 105 4G.

## Motivation

Modern smartphones provide powerful functionality, but they also
introduce constant distractions and unnecessary complexity.

Traditional feature phones offer a simpler experience, but lack
access to many essential digital services.

Feature Phone Gateway aims to bridge this gap without requiring
native applications or modern smartphone hardware.

## Hardware Prototype

The gateway interface has been successfully accessed from a physical
Nokia 105 4G through an HTTPS tunnel.

The interface is designed around:

- Physical keypad navigation
- Small displays
- Limited browser capabilities
- Lightweight HTML
- Server-side rendering
- Minimal client-side processing
- No JavaScript dependency for the core navigation

## Architecture

```mermaid
flowchart TD
    A[Feature Phone / Nokia 105 4G]
    B[HTTPS Gateway]
    C[Spring Security]
    D[Spring MVC / Thymeleaf]
    E[Service Layer]
    F[Telegram Session Manager]
    G[TDLib Java / JNI]
    H[Telegram Network]
    I[(PostgreSQL)]
    J[Local TDLib Storage]

    A --> B
    B --> C
    C --> D
    D --> E
    E --> F
    E --> I
    F --> G
    G --> H
    G --> J
```

The application uses a modular backend architecture with clear
separation between presentation, business logic, external service
integration, persistence, and session lifecycle management.

## Current Features

### Gateway Authentication

- Spring Security authentication
- BCrypt password hashing
- Server-side HTTP sessions
- CSRF protection
- User-specific Telegram session access

### Telegram Integration

- Native TDLib integration through Java JNI
- Telegram phone number authentication
- Verification code handling
- Two-factor authentication support
- Chat list retrieval
- Message history retrieval
- Text message sending
- Initial chat and message synchronization

### Multi-User and Multi-Account Architecture

The gateway is designed to support multiple users, each with
independent Telegram accounts and sessions.

- UUID-based session identification
- User ownership validation
- Independent TDLib client instances
- Isolated session storage directories
- Persistent session metadata
- Session restoration mechanism
- Account ownership constraints at the database level

### Session Lifecycle Management

Telegram sessions follow an explicit lifecycle:

```mermaid
stateDiagram-v2
    [*] --> CREATED
    CREATED --> AUTHORIZING
    AUTHORIZING --> INITIALIZING
    INITIALIZING --> AUTHORIZED
    AUTHORIZING --> FAILED
    INITIALIZING --> FAILED
    AUTHORIZED --> CLOSING
    FAILED --> CLOSING
    CLOSING --> CLOSED
    CLOSED --> [*]
```

Session state transitions are managed using atomic operations
to reduce race conditions during concurrent execution.

## Engineering Highlights

### Concurrency and Thread Safety

The application uses Java concurrency primitives to coordinate
Telegram clients and session lifecycle operations.

- ConcurrentHashMap for active session management
- AtomicReference for session state transitions
- AtomicBoolean for synchronization guards
- Compare-and-swap operations
- ReentrantReadWriteLock for coordinating session creation
  and application shutdown
- CompletableFuture for asynchronous TDLib communication
- Dedicated asynchronous event processing

### Database Consistency and Idempotency

PostgreSQL is used for persistent gateway data and Telegram metadata.

Message persistence uses atomic PostgreSQL UPSERT operations:

```sql
INSERT INTO telegram_message (...)
VALUES (...)
ON CONFLICT (telegram_chat_id, telegram_message_id)
DO UPDATE SET ...;
```

This approach prevents duplicate message records during concurrent
processing and repeated synchronization.

Additional consistency mechanisms include:

- Unique database constraints
- Foreign key constraints
- Transactional persistence
- Pessimistic locking during account binding
- Database-managed message deduplication

### Persistent Session Restoration

Telegram session metadata is stored in PostgreSQL, while native
TDLib session data is maintained in isolated filesystem directories.

The application includes a startup restoration mechanism for
previously registered restorable sessions.

### Graceful Shutdown

The application includes a coordinated shutdown mechanism designed to:

- Prevent new session creation during shutdown
- Close registered TDLib clients
- Await asynchronous client termination
- Handle shutdown timeouts and interruptions
- Preserve session data for subsequent restoration

## Technology Stack

| Technology | Purpose |
|---|---|
| Java 21 | Core application development |
| Spring Boot 4 | Application framework |
| Spring MVC | HTTP request handling |
| Spring Security | Authentication and authorization |
| Thymeleaf | Server-side HTML rendering |
| TDLib / JNI | Native Telegram integration |
| PostgreSQL 17 | Persistent data storage |
| Spring Data JPA | Persistence abstraction |
| Hibernate | Object-relational mapping |
| Liquibase | Database schema migrations |
| Docker Compose | Local infrastructure |
| Maven | Build and dependency management |
| JUnit | Automated testing |
| Testcontainers | Database integration testing |
| Cloudflare Tunnel | Temporary hardware demonstration |

## Project Structure

```text
feature-phone-gateway/
├── docs/
│   └── images/
│       └── nokia-prototype.jpg
├── src/
│   ├── main/
│   │   ├── java/com/murat/featurephone/
│   │   │   ├── config/
│   │   │   ├── persistence/
│   │   │   ├── security/
│   │   │   ├── service/
│   │   │   └── telegram/
│   │   │       ├── dto/
│   │   │       └── session/
│   │   └── resources/
│   │       ├── db/changelog/
│   │       ├── static/
│   │       └── templates/
│   └── test/
├── compose.yaml
├── pom.xml
├── run.sh
└── README.md
```

## Testing

The project includes PostgreSQL integration tests using
Testcontainers.

Database persistence tests cover:

- Message insertion
- Message updates through UPSERT
- Message uniqueness
- Identical external message IDs in different chats
- Concurrent writes using platform threads
- Concurrent writes using Java 21 virtual threads

Concurrent test scenarios use 100 write operations targeting
the same message identity to verify database-level deduplication.

## Getting Started

### Prerequisites

- Java 21
- Maven
- Docker and Docker Compose
- PostgreSQL
- Telegram API credentials
- Compatible TDLib Java bindings and native libraries

### 1. Clone the repository

```bash
git clone https://github.com/muratjan289/feature-phone-gateway.git
cd feature-phone-gateway
```

### 2. Start local infrastructure

```bash
docker compose up -d
```

### 3. Configure the environment

Create a local `.env` file with the required database connection
settings, Telegram API credentials, native library configuration,
and gateway authentication settings.

Refer to `application.properties` for the application's
configuration requirements.

Telegram API credentials can be obtained from:

https://my.telegram.org

Never commit credentials or Telegram session data to Git.

### 4. Start the application

```bash
chmod +x run.sh
./run.sh
```

### 5. Open the gateway

```text
http://localhost:8080
```

A gateway user with a BCrypt password hash must be provisioned
before authentication.

Local account provisioning and native TDLib installation currently
require additional manual configuration.

### 6. Run tests

```bash
./mvnw test
```

Docker must be running for Testcontainers integration tests.

## Roadmap

### Telegram

- [x] TDLib integration
- [x] Multi-user session architecture
- [x] Multi-account session management
- [x] Telegram authorization workflow
- [x] Persistent session metadata
- [x] Chat and message synchronization
- [x] Atomic message UPSERT
- [x] Concurrent persistence integration tests
- [x] Gateway authentication
- [x] Physical feature phone interface
- [ ] Real-time message persistence
- [ ] Unread message notifications
- [ ] Account logout and session cleanup
- [ ] Message pagination
- [ ] Comprehensive session lifecycle testing

### Additional Services

- [ ] Gmail integration
- [ ] AI Assistant integration
- [ ] Weather service
- [ ] RSS news aggregation
- [ ] Calendar integration

### Infrastructure and Security

- [ ] Production deployment
- [ ] Containerized TDLib runtime
- [ ] Encryption of sensitive session data
- [ ] Secure key management
- [ ] Rate limiting
- [ ] Automated CI/CD pipeline
- [ ] Application monitoring and metrics
- [ ] Comprehensive security testing

## Security and Limitations

Feature Phone Gateway is currently an experimental prototype
under active development.

The project is not intended for production use at this stage.

Current limitations include:

- Native TDLib installation requirements
- Limited browser capabilities on feature phones
- Incomplete real-time message persistence
- Manual local user provisioning
- Incomplete session encryption and key management
- Pending end-to-end security and session restoration testing

Cloud-based feature phone browsers may process sensitive information
on external infrastructure. Real account credentials should not be
used through untrusted browser environments.

The additional services displayed in the prototype menu represent
planned integrations rather than completed functionality.

## Author

**Murat Khalilov**

Java Backend Developer

Interested in backend engineering, concurrent systems,
database consistency, distributed architectures, and
resource-efficient software.

## Project Philosophy

> Modern functionality does not always require modern hardware.

**Less phone. More life.**
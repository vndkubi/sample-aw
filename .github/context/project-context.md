# Project Context

## Technology Stack
- **Language**: Java 11
- **Platform**: Jakarta EE 8
- **Build Tool**: Maven 3.x
- **Testing**: JUnit 5, Mockito 4.x
- **JSON**: JSON-B (Jakarta JSON Binding)
- **Validation**: Bean Validation 2.0
- **Persistence**: JPA 2.2 (Jakarta Persistence)
- **REST**: JAX-RS 2.1 (Jakarta RESTful Web Services)
- **CDI**: CDI 2.0 (Contexts and Dependency Injection)
- **Server**: Payara / WildFly / OpenLiberty (Jakarta EE 8 compatible)

## Architecture
```
┌─────────────────────────────────────────────┐
│                   Client                     │
│              (HTTP Request)                  │
└─────────────────┬───────────────────────────┘
                  │
┌─────────────────▼───────────────────────────┐
│            Controller Layer                  │
│  (JAX-RS Resources, Validation, Response)    │
└─────────────────┬───────────────────────────┘
                  │
┌─────────────────▼───────────────────────────┐
│              Logic Layer                     │
│  (Business Rules, Orchestration, Mapping)    │
└──────────┬──────────────────┬───────────────┘
           │                  │
┌──────────▼──────┐  ┌───────▼───────────────┐
│    DAO Layer    │  │    Client Layer        │
│  (JPA/JDBC)    │  │  (External APIs)       │
└──────────┬──────┘  └───────┬───────────────┘
           │                  │
┌──────────▼──────┐  ┌───────▼───────────────┐
│    Database     │  │  External Services     │
└─────────────────┘  └───────────────────────┘
```

## Domain Context
- **Apple Wallet**: Digital wallet service for managing payment cards, passes, and transactions
- **Core Entities**: Wallet, Card, Pass, Transaction, User
- **Business Rules**: Card validation, transaction limits, pass expiration, etc.

## Environment
- Java 11 (LTS)
- Maven for dependency management
- Jakarta EE 8 application server
- Database: configurable (H2 for dev, PostgreSQL/MySQL for production)

## Copilot Memory Notes
- Memory is repository-scoped and may evolve over time.
- Prefer storing durable conventions in instructions; keep transient task detail in PR/issue context.
- Periodically review and curate long-lived conventions to avoid stale guidance.

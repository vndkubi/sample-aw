# Apple Wallet

Jakarta EE 8 application with a 3-layer architecture.

## Technology Stack
- **Java 11**
- **Jakarta EE 8** (JAX-RS, CDI, JPA, JSON-B, Bean Validation)
- **JUnit 5** + **Mockito 4** for testing
- **Maven** for build management

## Architecture
```
Controller Layer  →  Logic Layer  →  DAO/Client Layer
  (JAX-RS)         (Business)       (JPA / HTTP Client)
```

## Package Structure
```
com.apple.wallet
├── controller/        # REST endpoints (JAX-RS)
├── logic/             # Business logic services
├── dao/               # Data Access Objects (JPA)
├── client/            # External HTTP service clients
├── model/
│   ├── entity/        # JPA entities
│   ├── dto/           # Data Transfer Objects
│   └── enums/         # Enumerations
├── exception/         # Custom exceptions
│   └── mapper/        # JAX-RS exception mappers
├── config/            # Application configuration
└── util/              # Utility classes
```

## Build & Run

### Build
```bash
mvn clean package
```

### Run Tests
```bash
mvn test
```

### Deploy
Deploy the generated `target/apple-wallet.war` to a Jakarta EE 8 compatible server (Payara, WildFly, OpenLiberty).

## API Base Path
All REST endpoints are available under `/api/*`

### Health Check
```
GET /api/health
```

## Naming Conventions
| Type | Pattern | Example |
|------|---------|---------|
| Controller | `XxxController` | `WalletController` |
| Logic | `XxxLogic` | `WalletLogic` |
| DAO | `XxxDao` | `WalletDao` |
| Client | `XxxClient` | `PaymentClient` |
| Entity | `XxxEntity` | `WalletEntity` |
| DTO | `XxxDto` | `WalletDto` |
| Test | `XxxTest` | `WalletLogicTest` |

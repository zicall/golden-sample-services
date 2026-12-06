# Backbase Golden Sample Microservices

A reference cloud-native microservices system built with **Backbase Service SDK**, **Spring Boot 3**, and **Java 21 LTS**. It demonstrates API-first development (OpenAPI/BOAT), service-owned Liquibase schemas, composite service aggregation with compensating rollback, asynchronous domain events over ActiveMQ, consumer-driven contract testing (Pact), Testcontainers integration testing, centralized configuration, and containerized local/Kubernetes deployments.

---

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| **Runtime & Framework** | Java 21 LTS, Spring Boot `3.3.3`, Backbase Service SDK `18.0.1` |
| **Configuration** | Spring Cloud Config Server `2023.0.1` (`config-server`) |
| **API & Codegen** | OpenAPI 3.0.3, Backbase OpenAPI Tools (`boat-maven-plugin`), JSON Schema Events |
| **Persistence** | Spring Data JPA, MySQL `8.0.36`, Liquibase (per-service migrations), Multi-tenancy |
| **Messaging** | Apache ActiveMQ Classic `5.18.6` (Spring Cloud Stream / JMS) |
| **Mapping & Validation** | MapStruct, Lombok, Jakarta Bean Validation |
| **Testing** | JUnit 5, Testcontainers `1.21.4` (MySQL/MariaDB/MSSQL), Pact `4.6.1`, ArchUnit |
| **Observability & Docs** | Micrometer + Zipkin `3.4.2`, Prometheus `v2.55.1`, Grafana `11.3.0`, Swagger UI `v5.17.14` |
| **Packaging & Ops** | Maven Wrapper (`./mvnw`), Multi-stage Dockerfiles, Docker Compose, Helm Charts |

---

## Architecture

### System Landscape

Each core microservice owns its own database schema and Liquibase migrations. **Store** acts as a composite BFF/aggregator over **Product** and **Review**, while **Product** publishes domain events to ActiveMQ consumed by **Review**.

```mermaid
flowchart LR
    client["Customer / Web Client"]
    ext["External Integration System"]

    subgraph platform["Backbase Platform Stack (optional: --profile platform)"]
        edge["Edge Gateway (:8080)"]
        auth["Auth Service (:7778)"]
        token["Token Converter (:7779)"]
        eureka["Eureka Registry (:8761)"]
    end

    subgraph core["Core Microservices (default profile)"]
        store["Store Service (:9917) - Composite / BFF"]
        product["Product Service (:9915) - CRUD + Event Publisher"]
        review["Review Service (:9916) - CRUD + Event Consumer"]
        cfg["Config Server (:8888) - Native Git/FS Repo"]
    end

    subgraph data["Data & Messaging (data-net)"]
        productDb[("MySQL: product DB")]
        reviewDb[("MySQL: review DB")]
        mq[["ActiveMQ Broker (:61616)"]]
    end

    subgraph obs["Observability (optional: --profile observability)"]
        prom["Prometheus (:9090)"]
        grafana["Grafana (:3000)"]
        zipkin["Zipkin (:9411)"]
        swagger["Swagger UI (:8085)"]
    end

    client -->|"/client-api/v1"| store
    client -.->|"optional gateway"| edge
    edge -.-> auth
    edge -.-> token
    edge -.-> eureka
    edge -.-> store

    ext -->|"/integration-api/v1"| product

    store -->|"/service-api/v1"| product
    store -->|"/service-api/v2"| review

    product -->|"JDBC + Liquibase"| productDb
    review -->|"JDBC + Liquibase"| reviewDb

    product -->|"ProductCreated / Deleted"| mq
    mq -->|"Async Event Listener"| review

    cfg -.->|"Externalized Config"| core
    core -.->|"Spans"| zipkin
    prom -.->|"Scrape /actuator/prometheus"| core
    grafana -.-> prom
```

### Key Request & Event Flows

```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant Store as Store Service (:9917)
    participant Product as Product Service (:9915)
    participant Review as Review Service (:9916)
    participant MQ as ActiveMQ Broker

    rect rgb(240, 248, 255)
        Note over Client,Review: Composite Read (Synchronous Aggregation)
        Client->>Store: GET /client-api/v1/product-composite/{id}
        Store->>Product: GET /service-api/v1/products/{id}
        Product-->>Store: 200 Product
        Store->>Review: GET /service-api/v2/products/{id}/reviews
        Review-->>Store: 200 Review[]
        Store-->>Client: 200 ProductAggregate (Header: X-Store-Theme)
    end

    rect rgb(245, 255, 245)
        Note over Client,MQ: Product Lifecycle & Async Domain Events
        Client->>Product: POST /service-api/v1/products
        Product->>Product: Persist Product (afterCommit hook)
        Product-)MQ: Emit ProductCreatedEvent
        MQ-)Review: Consume ProductCreatedEvent
        Product-->>Client: 200 ProductId
    end
```

### Services Overview

- **Product Service (`services/product`)** — Manages product catalog records (`productId`, `name`, `weight`, `createDate`), owns its Liquibase migrations (`services/product/src/main/resources/db/`), exposes `/service-api/v1` and `/integration-api/v1`, and publishes `ProductCreatedEvent` / `ProductDeletedEvent` after transaction commit.
- **Review Service (`services/review`)** — Manages product reviews (`reviewId`, `productId`, `author`, `subject`, `content`, `stars`), owns its Liquibase migrations (`services/review/src/main/resources/db/`), exposes `/service-api/v2` (and deprecated `/service-api/v1`), and consumes product events from ActiveMQ.
- **Store Service (`services/store`)** — Composite service exposing `/client-api/v1/product-composite` that orchestrates calls to Product and Review (with best-effort compensating cleanup if partial review creation fails).
- **Config Server (`config-server`)** — Spring Cloud Config Server backed by `config/repo/` and secured with HTTP Basic Auth.

---

## Repository Structure

```text
.
├── api/                                # OpenAPI 3.0.3 specs & JSON event schemas
│   ├── product-api/                    # Product Service & Integration APIs + events
│   ├── review-service-api/             # Review Service API v1 (deprecated) & v2
│   ├── store-client-api/               # Store Composite Client API v1
│   └── store-integration-enricher-api/ # Store Product Enricher webhook API
├── services/                           # Deployable microservices + shared build/docs
│   ├── assembly/                       # Maven assembly descriptors (api.xml, liquibase.xml)
│   ├── docs/database/                  # Liquibase guidelines, identifier strategies, SchemaSpy
│   ├── product/                        # Product microservice + embedded Liquibase scripts
│   ├── review/                         # Review microservice + embedded Liquibase scripts
│   ├── store/                          # Store composite microservice
│   └── Dockerfile                      # Shared Java 21 non-root runtime image
├── config-server/                      # Spring Cloud Config Server + layered Dockerfile
├── config/                             # Runtime configs (MySQL init.sql, auth, Prometheus/Grafana, repo/)
├── charts/                             # Helm charts for Kubernetes (product, review, store)
├── diagrams/                           # PlantUML C4 source diagrams
├── .github/workflows/                  # CI pipelines (verify, publish, docker images)
├── docker-compose.yaml                 # Modular Compose stack (core, observability, platform)
├── .env.example                        # Documented environment variable template
└── pom.xml                             # Root Maven reactor POM
```

---

## Prerequisites

- **JDK 21 LTS** (e.g. Eclipse Temurin 21) configured in `JAVA_HOME`
- **Docker Desktop** (or Docker Engine with Compose v2)
- **Backbase Maven Repository credentials** in `~/.m2/settings.xml` (for `com.backbase.buildingblocks` artifacts; ensure Maven Central is listed before `backbase`)
- **IDE**: IntelliJ IDEA or VS Code with the **Lombok** plugin enabled

---

## Build & Test

Use the included Maven Wrapper (`./mvnw` on macOS/Linux, `.\mvnw.cmd` on Windows):

```bash
# Full build: OpenAPI codegen, unit tests, Pact tests, Testcontainers ITs, and packaged JARs/ZIPs
./mvnw clean verify -Plocal

# Fast local packaging (skips tests; includes MySQL driver via -Plocal)
./mvnw clean package -DskipTests -Plocal

# Build a single service
./mvnw -pl services/product clean package -DskipTests -Plocal
```

> **Note:** Each service packages both its executable Spring Boot JAR and attached `*-api.zip` / `*-liquibase.zip` artifacts.

---

## Running Locally with Docker Compose

1. **Prepare environment variables** (first time only):
   ```bash
   cp .env.example .env
   ```
2. **Build executable JARs**:
   ```bash
   ./mvnw clean package -DskipTests -Plocal
   ```
3. **Start the desired stack profile**:

   ```bash
   # Core stack only (mysql, message-broker, config-server, product, review, store)
   docker compose up -d --build

   # Core + Observability (Prometheus, Grafana, Zipkin, Swagger UI)
   docker compose --profile observability up -d --build

   # Core + Backbase Platform (Edge, Auth, Token Converter, Eureka — requires `docker login repo.backbase.com`)
   EUREKA_ENABLED=true docker compose --profile platform up -d --build

   # Stop and remove containers (add -v to wipe MySQL/Prometheus/Grafana volumes)
   docker compose down
   ```

### Local Service Endpoints

All host ports bind to `127.0.0.1` by default (configurable via `BIND_ADDR` in `.env`).

| Service | Profile | Local URL | Notes |
| :--- | :--- | :--- | :--- |
| **Product Service** | default | `http://localhost:9915` | `/service-api/v1/products`, `/actuator/health` |
| **Review Service** | default | `http://localhost:9916` | `/service-api/v2/products/{id}/reviews`, `/actuator/health` |
| **Store Service** | default | `http://localhost:9917` | `/client-api/v1/product-composite/{id}`, `/actuator/health` |
| **Config Server** | default | `http://localhost:8888` | Basic Auth (`dev-usr` / `dev-pwd`) |
| **ActiveMQ Console** | default | `http://localhost:8161` | OpenWire on `61616` (`admin` / `admin`) |
| **MySQL** | default | `127.0.0.1:3306` | Schemas: `product`, `review` |
| **Prometheus** | `observability` | `http://localhost:9090` | Scrapes `/actuator/prometheus` |
| **Grafana** | `observability` | `http://localhost:3000` | Pre-provisioned dashboards (`admin` / `backbase`) |
| **Zipkin** | `observability` | `http://localhost:9411` | Distributed tracing UI |
| **Swagger UI** | `observability` | `http://localhost:8085` | Interactive OpenAPI explorer |
| **Edge / Eureka** | `platform` | `http://localhost:8080` / `:8761` | Backbase IPS gateway & service discovery |

---

## API Quick Smoke Test

```bash
# 1. Verify services are healthy
curl -s http://localhost:9915/actuator/health
curl -s http://localhost:9916/actuator/health
curl -s http://localhost:9917/actuator/health

# 2. Create a product with an initial review via Store
curl -i -X POST http://localhost:9917/client-api/v1/product-composite \
  -H "Content-Type: application/json" \
  -d '{"name":"Coke","weight":100,"createDate":"2020-09-01","reviews":[{"author":"John Doe","subject":"Great","content":"Very nice!"}]}'

# 3. Fetch the aggregated product + reviews
curl -i http://localhost:9917/client-api/v1/product-composite/1

# 4. Query core services directly
curl -s http://localhost:9915/service-api/v1/products
curl -s http://localhost:9916/service-api/v2/products/1/reviews
```

*(On Windows PowerShell 5.1, use `curl.exe` instead of `curl`.)*

---

## Documentation

- [Testcontainers Guide](TESTCONTAINERS.md) — Running multi-database integration tests (MySQL, MariaDB, SQL Server)
- [Consumer-Driven Contract Testing (Pact)](CDCT.md) — Store/Product contract verification workflow
- [Liquibase Guidelines](services/docs/database/LIQUIBASE_GUIDELINES.md) — Schema versioning and migration rules
- [Database Identifier Strategies](services/docs/database/DATABASE_IDENTIFIER_STRATEGIES.md) — Multi-DB primary key strategies
- [Changelog Generation](services/docs/database/GENERATE_CHANGELOG.md) — Generating Liquibase changelogs with `-PgenerateChangeLog`
- [Service Specs & OpenAPI](api/README.md) — Working with BOAT and OpenAPI contracts

---

## Contributing

1. Create a feature branch from `main`.
2. Follow [Semantic Commit Messages](https://seesparkbox.com/foundry/semantic_commit_messages).
3. Ensure `./mvnw clean verify -Plocal` passes before opening a pull request.

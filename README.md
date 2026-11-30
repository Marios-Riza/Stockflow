# StockFlow

**Full-stack inventory, purchasing and sales management system**

[![StockFlow CI](https://github.com/Marios-Riza/Stockflow/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/Marios-Riza/Stockflow/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-ED8B00)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.2.0-6DB33F)
![React](https://img.shields.io/badge/React-TypeScript-149ECA)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-18-336791)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED)

StockFlow is a portfolio application that models the end-to-end inventory lifecycle of a technology retailer: catalog management, supplier purchasing, customer checkout, order fulfillment, stock traceability and business reporting. Its central engineering goal is to preserve inventory correctness even when requests are concurrent, retried or interrupted.

[Features](#features) · [Architecture](#architecture) · [Quick start](#quick-start) · [Testing](#testing) · [Documentation](#documentation)

## Features

| Administrator / manager | Customer |
| --- | --- |
| Inventory dashboard and stock alerts | Searchable product catalog with category, price and availability filters |
| Product CRUD, categories, SKU uniqueness, archiving and image uploads | Product details and persistent account-scoped browser cart |
| Customer and supplier records | Checkout with safe retries |
| Sales order fulfillment and cancellation | Personal order history and eligible cancellation |
| Purchase ordering and stock receipt | Account registration, profile and password management |
| Stock movement audit and CSV business reporting | Role-restricted access to personal data |

Administrators can additionally create, activate and deactivate manager accounts. Managers cannot administer employees. All authorization is enforced by the API, not just by the navigation interface.

## Application screenshots

[Open the screenshot gallery](docs/screenshots/README.md) for the administrator dashboard, business reports, customer catalog and order details.

## Engineering highlights

- **Transactional inventory:** sales reserve stock on creation; eligible cancellations restore it once. Purchase orders increase stock only when received. Related order, inventory and audit writes commit or roll back together.
- **Concurrency control:** pessimistic row locking in a consistent order protects simultaneous sales; optimistic product versions reject stale inventory edits.
- **Idempotent checkout:** a UUID request key and database uniqueness constraint protect against duplicate orders during uncertain network retries.
- **Security:** Spring Security, HS256 JWTs, BCrypt password hashing, database-backed revocable sessions, ownership checks and bounded login/registration throttling.
- **Data integrity:** 14 versioned Flyway migrations, relational constraints, immutable order-item snapshots and stock movement history.
- **Reporting:** inclusive UTC date filters, delivered sales, received purchases, order statuses, top-selling products and current inventory retail value. CSV export protects against spreadsheet formula injection.
- **Delivery:** multi-stage Docker builds, Nginx reverse proxy, health checks, persistent PostgreSQL volume, committed npm lockfile and automated GitHub Actions checks.

## Technology stack

| Layer | Technologies |
| --- | --- |
| Backend | Java 21, Spring Boot, Spring MVC, Spring Security, Spring Data JPA, Hibernate, JdbcTemplate |
| Frontend | React, TypeScript, Vite, responsive CSS |
| Database | PostgreSQL 18, SQL, Flyway |
| API | REST, JSON, multipart uploads, OpenAPI / Swagger UI |
| Testing | JUnit, Mockito, real PostgreSQL integration tests, HTTP smoke checks |
| Tooling | Maven Wrapper, npm, Git, Docker Compose, Nginx, GitHub Actions |

## Architecture

```mermaid
flowchart LR
    B[Browser] -->|HTTP :8088| N[Nginx + React]
    N -->|/api| S[Spring Boot :8080]
    subgraph Backend
      S --> A[Security + validation]
      A --> C[REST controllers]
      C --> L[Transactional services]
      L --> J[JPA / Hibernate]
      L --> Q[JdbcTemplate]
    end
    J --> D[(PostgreSQL :5432)]
    Q --> D
    F[Flyway] --> D
    D --> V[(Persistent volume)]
```

The Compose network isolates service-to-service traffic. Nginx serves the compiled frontend and proxies API requests to the Java application. The database is not published on a host port. Local frontend and backend ports are bound to loopback.

The database has 12 application tables covering products, categories, images, customers, suppliers, sales and purchase orders with line items, stock movements, accounts and sessions. See the [complete ER diagram and checkout sequence](docs/ARCHITECTURE.md).

## Quick start

### Prerequisites

- Git and Docker Desktop (or Docker Engine with Compose).
- Windows PowerShell for the included setup scripts.
- Java 21 locally only if generating the optional catalog artwork.

Clone the repository and run from its root:

```powershell
git clone https://github.com/Marios-Riza/Stockflow.git
cd Stockflow
powershell -ExecutionPolicy Bypass -File .\scripts\init-docker.ps1
docker compose up -d --build --wait --wait-timeout 180
```

| Service | Local address |
| --- | --- |
| StockFlow | http://localhost:8088 |
| Backend | http://localhost:18080 |
| Swagger UI (if enabled) | http://localhost:18080/swagger-ui/index.html |

The setup script creates a private, ignored `.env` with random credentials. The initial administrator email is `admin@stockflow.local`; retrieve the password from `STOCKFLOW_DOCKER_ADMIN_PASSWORD` in that file. Never commit or share the file.

### Optional portfolio demonstration

With the stack running:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\seed-demo.ps1
powershell -ExecutionPolicy Bypass -File .\scripts\enrich-demo.ps1
```

The fictional dataset includes 40 products, six categories, eight suppliers, 15 historical customer records, 60 sales orders and 18 purchase orders across four weeks. The second script creates original product illustrations and adds a manager and customer login with random passwords stored in the ignored `.env.demo-accounts` file. No external image services are required.

Try signing in as a customer, adding a product to the cart and placing an order. Then sign in as staff to inspect the order and stock movement. See the [demo guide](docs/DEMO.md) for details.

### Stop or restart

```powershell
docker compose down
docker compose up -d --wait
```

The PostgreSQL named volume survives ordinary container removal. **Do not use `docker compose down -v` unless you intend to delete the demo database.**

For native development and troubleshooting, see the [Docker guide](docs/DOCKER.md), [frontend guide](frontend/README.md) and [security setup](SECURITY.md).

## Testing

The Java suite contains **24 automated tests**: 16 unit tests and eight PostgreSQL integration tests. Integration cases exercise the real database and include transaction rollback, concurrent stock reservations, idempotent retry, stale product versions, role and ownership enforcement, report totals and generated OpenAPI documentation.

```powershell
.\mvnw.cmd test
cd frontend
npm ci
npm run build
```

The integration suite is opt-in locally and requires a separate `stockflow_test` database. Follow the [testing guide](docs/TESTING.md) to enable it. GitHub Actions enables all tests, checks for zero skips, compiles the frontend, builds and smoke-tests the complete Compose stack, then exercises the demo seed, image upload and account setup twice.

[View CI runs and test artifacts](https://github.com/Marios-Riza/Stockflow/actions)

## Documentation

| Guide | Contents |
| --- | --- |
| [Architecture](docs/ARCHITECTURE.md) | System diagram, ERD, checkout transaction sequence |
| [API reference](docs/API.md) | Swagger, permissions, endpoint contracts and error handling |
| [Code walkthrough](docs/CODE_WALKTHROUGH.md) | Implementation decisions and code structure |
| [Testing](docs/TESTING.md) | Unit, integration and security smoke tests |
| [Docker](docs/DOCKER.md) | Configuration, operation and deployment considerations |
| [Demo data](docs/DEMO.md) | Repeatable synthetic business dataset and illustrations |
| [Security](SECURITY.md) | Authentication and local credential configuration |

## Project structure

```text
StockFlow/
├── src/main/java/com/stockflow/    # Controllers, services, repositories, models, DTOs, security
├── src/main/resources/db/         # Flyway migrations
├── src/test/                     # Java test suite
├── frontend/                     # React + TypeScript application and Nginx configuration
├── scripts/                      # Demo setup and security checks
├── docs/                         # Architecture and technical documentation
├── .github/workflows/ci.yml       # CI pipeline
├── Dockerfile                    # Java multi-stage build
└── compose.yaml                  # Three-service local environment
```

## Current scope and limitations

StockFlow is a local demonstration and learning project, not a production-ready commerce platform. It does not collect payments, implement account recovery or email verification, or provide a hosted public deployment yet. Browser UI testing is currently manual. A public deployment would require HTTPS, managed secrets, least-privilege database credentials, backups and production-grade proxy/rate-limit and session handling. Report figures are order values and current retail inventory, not accounting profit or cash flow.

## Author

**Marios Riza** — Information Technology graduate and software development portfolio.

[GitHub profile](https://github.com/Marios-Riza)

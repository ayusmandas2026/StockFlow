# StockFlow — Enterprise Inventory & Order Management System

StockFlow is a production-oriented, full-stack enterprise application for managing products, multi-warehouse inventory, suppliers, procurement, purchase orders, goods receiving, customers, sales orders, stock reservations, warehouse transfers, analytics, and audit logging.

> **Current Status:** Phase 1 — Backend foundation, Docker PostgreSQL 18, Flyway, API standards, Swagger/OpenAPI, Checkstyle & tests.

## Technology Stack

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 3.4.5, Maven, Spring Web, Spring Data JPA, Hibernate, Spring Security (Phase 2), JWT (Phase 2), Jakarta Validation, Actuator |
| Database | PostgreSQL 18 (Docker on host port `5433`), Flyway |
| Frontend | React, TypeScript, Vite, Tailwind CSS (Phase 7) |
| API Docs | Springdoc OpenAPI 2.8.6 (Swagger UI) |
| Backend Testing | JUnit 5, Mockito, MockMvc, H2 (isolated `test` profile) |
| Frontend Testing | Vitest, React Testing Library (Phase 8) |
| Code Quality | Checkstyle (`maven-checkstyle-plugin`) |
| DevOps & Infra | Docker, Docker Compose, GitHub Actions, AWS EC2 |

## Repository Structure

```text
stockflow/
├── backend/                # Spring Boot 3 modular monolith (Java 21, Maven)
├── frontend/               # React + TypeScript + Vite SPA (Phase 7+)
├── infrastructure/         # Nginx, deployment configs & AWS EC2 manifests (Phase 9)
├── docs/                   # Architecture, DB design, API notes & phase checklist
├── scripts/                # Local dev & operational helper scripts
├── .github/workflows/      # GitHub Actions CI/CD pipelines (Phase 9)
├── docker-compose.yml      # Local PostgreSQL 18 dev database (port 5433)
├── .env.example            # Environment variable template (no real secrets)
├── .gitignore              # Git ignore rules
└── README.md
```

## Documentation

- [Architecture Overview](docs/architecture.md)
- [Database Design Strategy](docs/database-design.md)
- [Phase Checklist & Roadmap](docs/phase-checklist.md)

## Development Prerequisites

| Tool | Minimum / Recommended Version |
|---|---|
| Java (JDK) | 21 LTS |
| Apache Maven | 3.9+ |
| Node.js | 20 LTS or 22 LTS |
| npm | 10+ |
| Docker & Compose | Docker 24+, Compose v2+ |
| Git | 2.40+ |

## Local Development Setup (Phase 1)

1. **Create your local environment file** (never commit `.env`):
   ```bash
   cp .env.example .env
   ```
   Set a strong `POSTGRES_PASSWORD` (and matching `DB_PASSWORD`) inside `.env`.

2. **Start Docker PostgreSQL 18 (host port `5433`)**:
   ```bash
   docker compose up -d postgres
   ```

3. **Run backend build, tests & Checkstyle**:
   ```bash
   cd backend
   mvn clean verify
   ```

4. **Start the Spring Boot backend (`dev` profile)**:
   ```bash
   cd backend
   mvn spring-boot:run
   ```
   Ensure `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` are exported in your shell environment.

5. **Verify endpoints**:
   - Service status: `http://localhost:8080/api/v1/system/status`
   - Actuator health: `http://localhost:8080/actuator/health`
   - OpenAPI JSON: `http://localhost:8080/v3/api-docs`
   - Swagger UI: `http://localhost:8080/swagger-ui.html`

## License

Portfolio / Educational Project.

# StockFlow — Enterprise Inventory & Order Management System

StockFlow is a production-oriented, full-stack enterprise application for managing products, multi-warehouse inventory, suppliers, procurement, purchase orders, goods receiving, customers, sales orders, stock reservations, warehouse transfers, analytics, and audit logging.

> **Current Status:** Phase 0 — Architecture, repository structure, and environment setup.

## Technology Stack

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 3, Maven, Spring Web, Spring Data JPA, Hibernate, Spring Security, JWT, Jakarta Validation |
| Database | PostgreSQL, Flyway |
| Frontend | React, TypeScript, Vite, Tailwind CSS |
| API Docs | Springdoc OpenAPI (Swagger UI) |
| Backend Testing | JUnit 5, Mockito, MockMvc |
| Frontend Testing | Vitest, React Testing Library |
| Code Quality | Checkstyle |
| DevOps & Infra | Docker, Docker Compose, GitHub Actions, AWS EC2 |

## Repository Structure

```text
stockflow/
├── backend/                # Spring Boot 3 modular monolith (Phase 1+)
├── frontend/               # React + TypeScript + Vite SPA (Phase 7+)
├── infrastructure/         # Nginx, deployment configs & AWS EC2 manifests (Phase 9)
├── docs/                   # Architecture, DB design, API notes & phase checklist
├── scripts/                # Local dev & operational helper scripts
├── .github/workflows/      # GitHub Actions CI/CD pipelines (Phase 9)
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
| PostgreSQL | 15+ (Docker or local instance) |
| Docker & Compose | Docker 24+, Compose v2+ |
| Git | 2.40+ |

## Quick Setup (Phase 0)

1. Copy `.env.example` to `.env` and fill in local values:
   ```bash
   cp .env.example .env
   ```
2. Backend, database migrations, and frontend build/run commands will be added as Phases 1–7 are implemented.

## License

Portfolio / Educational Project.

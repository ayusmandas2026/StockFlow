# StockFlow — Enterprise Inventory & Order Management System

StockFlow is a production-oriented, full-stack enterprise application for managing products, multi-warehouse inventory, suppliers, procurement, purchase orders, goods receiving, customers, sales orders, stock reservations, warehouse transfers, analytics, and audit logging.

> **Current Status:** Phase 7 — React + TypeScript + Vite enterprise frontend integrated with the Spring Boot 3 / PostgreSQL 18 backend APIs.

## Technology Stack

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 3.4.5, Maven, Spring Web, Spring Data JPA, Hibernate, Spring Security 6, JWT (`jjwt` 0.12.6), Jakarta Validation, Actuator |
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
- [Security & RBAC Architecture](docs/security.md)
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

## Local Development Setup (Phase 2)

1. **Create your local environment file** (never commit `.env`):
   ```bash
   cp .env.example .env
   ```
   Set a strong `POSTGRES_PASSWORD` (and matching `DB_PASSWORD`) and a Base64-encoded 256-bit+ `JWT_SECRET` (e.g., `openssl rand -base64 48`) inside `.env`.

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
   Ensure `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, and `JWT_SECRET` are exported in your shell environment. Optionally set `APP_BOOTSTRAP_ADMIN_EMAIL` and `APP_BOOTSTRAP_ADMIN_PASSWORD` to provision an initial `ADMIN` user.

5. **Verify endpoints**:
   - Service status: `http://localhost:8080/api/v1/system/status`
   - Actuator health: `http://localhost:8080/actuator/health`
   - OpenAPI JSON: `http://localhost:8080/v3/api-docs`
   - Swagger UI: `http://localhost:8080/swagger-ui.html`
   - Auth endpoints: `POST /api/v1/auth/register`, `POST /api/v1/auth/login`, `POST /api/v1/auth/logout`, `GET /api/v1/auth/me`
   - Admin endpoints (`ADMIN` role): `/api/v1/users/**`, `GET /api/v1/audit-logs`
   - Catalog & warehouse endpoints (`GET` for all authenticated roles; writes for `ADMIN`/`INVENTORY_MANAGER`): `/api/v1/categories/**`, `/api/v1/products/**`, `/api/v1/warehouses/**`
   - Inventory endpoints (`GET` for all authenticated roles; adjustments for `ADMIN`/`INVENTORY_MANAGER`): `GET /api/v1/inventory`, `GET /api/v1/inventory/{id}`, `GET /api/v1/inventory/low-stock`, `POST /api/v1/inventory/adjustments`, `GET /api/v1/inventory/movements`
   - Supplier & procurement endpoints (`GET` for `ADMIN`/`PROCUREMENT_MANAGER`/`INVENTORY_MANAGER`; supplier/PO/receipt writes for `ADMIN`/`PROCUREMENT_MANAGER`; PO approve/reject for `ADMIN` only with self-approval blocked): `/api/v1/suppliers/**`, `/api/v1/purchase-orders/**`, `/api/v1/goods-receipts/**`
   - Customer & sales order endpoints (`GET` for `ADMIN`/`SALES_MANAGER`/`INVENTORY_MANAGER`; writes for `ADMIN`/`SALES_MANAGER`): `/api/v1/customers/**`, `/api/v1/sales-orders/**`, `GET /api/v1/inventory/reservations/**`
   - Transfers, analytics, reports & notifications: `/api/v1/transfers/**`, `/api/v1/analytics/**`, `/api/v1/reports/**` (`?format=csv` for formula-safe CSV export), `/api/v1/notifications/**` (strictly scoped to current user)

## Frontend Development Setup (Phase 7)

1. **Configure API base URL** (optional override):
   ```bash
   cd frontend
   cp .env.example .env
   ```
   Default: `VITE_API_BASE_URL=http://localhost:8080/api/v1`.

2. **Install dependencies**:
   ```bash
   cd frontend
   npm install
   ```

3. **Run frontend dev server** (`http://localhost:5173`):
   ```bash
   npm run dev
   ```

4. **Type-check, test & build**:
   ```bash
   npm run typecheck
   npm test
   npm run build
   ```

> **Session security note:** The frontend stores JWT access tokens strictly **in memory** (never in `localStorage` or `sessionStorage`). Refreshing the browser clears the session and prompts re-login.

## License

## Deployment

- **Zero-budget ($0/month) cloud deployment (Vercel + Render + Neon):** See [`docs/free-deployment.md`](docs/free-deployment.md) and [`render.yaml`](render.yaml) / [`frontend/vercel.json`](frontend/vercel.json).
- **Self-hosted Docker Compose / AWS EC2 reference:** See [`docs/deployment.md`](docs/deployment.md).

Quick local production-stack syntax check:
```bash
cp .env.prod.example .env.prod   # populate strong unique values locally (never commit)
docker compose -f docker-compose.prod.yml --env-file .env.prod config -q
```

Portfolio / Educational Project.

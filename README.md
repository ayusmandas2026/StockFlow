# StockFlow — Intelligent Inventory & Order Management System

<p align="center">
  <strong>Full-stack, multi-warehouse inventory and order management platform built with Java 21, Spring Boot 3, PostgreSQL 18, React 18, and TypeScript.</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Java-21-007396?logo=openjdk&logoColor=white" alt="Java 21" />
  <img src="https://img.shields.io/badge/Spring%20Boot-3.4.5-6DB33F?logo=springboot&logoColor=white" alt="Spring Boot 3.4.5" />
  <img src="https://img.shields.io/badge/React-18.3-61DAFB?logo=react&logoColor=black" alt="React 18.3" />
  <img src="https://img.shields.io/badge/TypeScript-5.7-3178C6?logo=typescript&logoColor=white" alt="TypeScript 5.7" />
  <img src="https://img.shields.io/badge/PostgreSQL-18-4169E1?logo=postgresql&logoColor=white" alt="PostgreSQL 18" />
  <img src="https://img.shields.io/badge/Flyway-V1--V6-CC0200?logo=flyway&logoColor=white" alt="Flyway V1-V6" />
  <img src="https://img.shields.io/badge/Docker-Multi--Stage-2496ED?logo=docker&logoColor=white" alt="Docker" />
</p>

<p align="center">
  <a href="https://stock-flow-nu-two.vercel.app"><strong>Live Frontend (Vercel)</strong></a>
  &nbsp;•&nbsp;
  <a href="https://stockflow-m013.onrender.com/api/v1/system/status"><strong>API Status (Render)</strong></a>
  &nbsp;•&nbsp;
  <a href="docs/architecture.md">Architecture</a>
  &nbsp;•&nbsp;
  <a href="docs/database-design.md">Database Design</a>
  &nbsp;•&nbsp;
  <a href="docs/security.md">Security</a>
  &nbsp;•&nbsp;
  <a href="docs/free-deployment.md">Deployment Guide</a>
</p>

> **Note on cold starts:** The backend runs on Render's free tier (`$0/month`), so the first request after ~15 minutes of inactivity may take **30–60 seconds** to wake up.

---

## Key Features

- **Multi-Warehouse Inventory & Immutable Stock Ledger**
  - Tracks `on_hand`, `reserved`, and derived `available` (`on_hand - reserved`) quantities per product and warehouse.
  - Prevents negative stock, over-receiving, overselling, and deadlocks using **pessimistic locking (`SELECT ... FOR UPDATE`)**, optimistic versioning (`@Version`), deterministic lock ordering, and **idempotency keys**.
  - Records every stock change in an immutable movement ledger (`INITIAL_STOCK`, `ADJUSTMENT_IN`, `ADJUSTMENT_OUT`, `PURCHASE_RECEIPT`, `SALES_FULFILMENT`, `TRANSFER_OUT`, `TRANSFER_IN`).
- **Catalog & Warehouse Management**
  - Full CRUD, normalized SKUs, search, category/active filters, pagination, status toggles, and safe deletion checks.
- **Supplier & Procurement Workflow**
  - Supplier registry, supplier-product links, and purchase order lifecycle (`DRAFT → PENDING_APPROVAL → APPROVED → PARTIALLY_RECEIVED → RECEIVED`, plus `REJECTED`/`CANCELLED`).
  - Self-approval prevention; inventory increases **only** upon confirmed goods receipt.
- **Customers, Sales Orders & Stock Reservations**
  - Sales order lifecycle (`DRAFT → PENDING_CONFIRMATION → CONFIRMED → PARTIALLY_FULFILLED → FULFILLED`, plus `CANCELLED`).
  - Confirming an order **reserves stock without deducting on-hand**; fulfilment deducts both `on_hand` and `reserved`; cancellation releases only unfulfilled reservations.
- **Inter-Warehouse Transfers**
  - Multi-stage transfer workflow tracking `in_transit` stock so transferred units cannot be sold at either warehouse until received.
- **Analytics Dashboard & Formula-Safe CSV Reports**
  - Database-backed aggregations (`BigDecimal` valuation, fulfilled-order revenue, low-stock & out-of-stock metrics) and 10 paginated reports with CSV formula-injection sanitization.
- **Private Notifications & Audit Logging**
  - Per-user `AFTER_COMMIT` notifications with deduplication keys and strict recipient privacy (currently wired for transfer dispatch and receipt events).
  - Centralized audit log (`audit_logs`) tracking authentication, role changes, and administrative actions.
- **Authentication & Role-Based Access Control (RBAC)**
  - Stateless HS256 JWT authentication with server-side token revocation on logout (`revoked_tokens`).
  - Frontend stores access tokens strictly **in memory** (never `localStorage` or `sessionStorage`).

---

## Architecture

```mermaid
flowchart LR
  User["Browser (Desktop / Mobile)"]
  FE["React 18 + TypeScript SPA<br/>Vercel Hobby (HTTPS)"]
  API["Spring Boot 3.4.5 REST API<br/>Render Free Docker (Java 21)"]
  DB[("PostgreSQL 18<br/>Neon Free (TLS)")]

  User -->|"HTTPS"| FE
  FE -->|"REST /api/v1 + Bearer JWT"| API
  API -->|"JPA + Flyway V1-V6<br/>Pessimistic Locking"| DB
```

The backend is structured as a **modular monolith** following strict layered separation (`Controller → Service → Repository → Entity`) with DTOs, mappers, Jakarta Validation, and a centralized `GlobalExceptionHandler`.

---

## Technology Stack

| Layer | Technologies |
|---|---|
| **Backend** | Java 21, Spring Boot 3.4.5, Spring Web, Spring Data JPA, Hibernate, Spring Security 6, `jjwt` 0.12.6, Jakarta Validation, Actuator, Springdoc OpenAPI 2.8.6 |
| **Database** | PostgreSQL 18, Flyway (`V1`–`V6`, UTC `TIMESTAMPTZ`, `ddl-auto: validate`) |
| **Frontend** | React 18.3, TypeScript 5.7, Vite 6.0, Tailwind CSS 3.4, React Router 6, TanStack Query 5, Axios, React Hook Form, Zod, Recharts, Lucide React |
| **Testing & Quality** | JUnit 5, Mockito, MockMvc, H2 (`test` profile), Checkstyle (`maven-checkstyle-plugin`), Vitest, React Testing Library |
| **Containers & CI/CD** | Multi-stage non-root Dockerfiles, Docker Compose, Nginx (HTTP bootstrap + HTTPS/Certbot), GitHub Actions (`ci.yml`, `cd-ec2.yml`) |
| **Cloud Hosting ($0/mo)** | Vercel Hobby (Frontend), Render Free Web Service (Backend), Neon Free PostgreSQL (Database) |

---

## Role-Based Access Control (RBAC)

| Module | `ADMIN` | `INVENTORY_MANAGER` | `PROCUREMENT_MANAGER` | `SALES_MANAGER` |
|---|---|---|---|---|
| Users & Audit Logs | Full | — | — | — |
| Products, Categories, Warehouses | Full | Full | Read | Read |
| Inventory & Stock Adjustments | Full | Full | Read | Read |
| Suppliers & Purchase Orders | Full (Approve) | Read | Full (No self-approve) | — |
| Goods Receipts | Full | Read | Full | — |
| Customers & Sales Orders | Full | Read | — | Full |
| Warehouse Transfers | Full | Full | — | — |
| Analytics & Reports | Full | Inventory / Transfers | Procurement | Sales |
| Notifications | Own only | Own only | Own only | Own only |

---

## Repository Structure

```text
StockFlow/
├── backend/                  # Spring Boot 3 modular monolith (17 controllers, 21 repos)
│   ├── src/main/resources/
│   │   ├── application*.yml  # default, dev, test, prod profiles
│   │   └── db/migration/     # Flyway migrations V1–V6
│   ├── Dockerfile            # Multi-stage non-root Java 21 JRE Alpine image
│   └── checkstyle.xml        # Strict code style enforcement
├── frontend/                 # React 18 + TypeScript + Vite SPA (15 lazy-loaded pages)
│   ├── Dockerfile            # Multi-stage Node 22 → Nginx 1.27 Alpine image
│   └── vercel.json           # Vercel SPA rewrites & security headers
├── infra/
│   ├── nginx/                # HTTP bootstrap & production HTTPS/Certbot configs
│   └── scripts/              # backup-postgres, restore-postgres, smoke-test, deploy, rollback
├── docs/                     # Architecture, DB design, security, deployment & checklist
├── .github/workflows/        # CI validation (ci.yml) & approval-gated CD (cd-ec2.yml)
├── docker-compose.yml        # Local PostgreSQL 18 dev database (port 5433)
├── docker-compose.prod.yml   # Self-hosted production Compose stack
├── render.yaml               # Render Free Web Service blueprint ($0/mo)
└── .env.example              # Environment variable template (no real secrets)
```

---

## API Overview (`/api/v1`)

| Area | Key Endpoints |
|---|---|
| **Auth** | `POST /auth/register`, `POST /auth/login`, `POST /auth/logout`, `GET /auth/me` |
| **Users & Audit** | `/users/**`, `GET /audit-logs` |
| **Catalog & Warehouses** | `/categories/**`, `/products/**`, `/warehouses/**` |
| **Inventory** | `GET /inventory`, `GET /inventory/low-stock`, `POST /inventory/adjustments`, `GET /inventory/movements`, `GET /inventory/reservations/**` |
| **Procurement** | `/suppliers/**`, `/suppliers/{id}/products/**`, `/purchase-orders/**` (`submit`, `approve`, `reject`, `cancel`), `/goods-receipts/**` |
| **Sales** | `/customers/**`, `/sales-orders/**` (`submit`, `confirm`, `fulfil`, `cancel`, `history`) |
| **Transfers** | `/transfers/**` (`submit`, `approve`, `dispatch`, `receive`, `cancel`, `history`) |
| **Analytics & Reports** | `/analytics/{dashboard,inventory,sales,procurement,transfers}`, `/reports/**` (`?format=csv`) |
| **Notifications & System** | `/notifications/**`, `GET /system/status`, `GET /actuator/health` |

---

## Local Quickstart

### Prerequisites
- Java 21 LTS, Maven 3.9+, Node.js 20/22 LTS, Docker & Compose v2+

### 1. Environment & Database
```bash
cp .env.example .env
# Populate POSTGRES_PASSWORD, DB_PASSWORD, and JWT_SECRET (e.g. openssl rand -base64 48)
docker compose up -d postgres
```

### 2. Backend (`http://localhost:8080`)
```bash
cd backend
mvn clean verify        # Compiles, runs 83 tests, checks Checkstyle (0 violations)
mvn spring-boot:run     # Runs dev profile against PostgreSQL 18 on port 5433
```
*(Optional: set `APP_BOOTSTRAP_ADMIN_EMAIL` and `APP_BOOTSTRAP_ADMIN_PASSWORD` to seed an initial `ADMIN` user on startup.)*
- Swagger UI (dev only): `http://localhost:8080/swagger-ui.html`
- Health check: `http://localhost:8080/actuator/health`

### 3. Frontend (`http://localhost:5173`)
```bash
cd frontend
cp .env.example .env
npm ci
npm run dev
```

### 4. Frontend Checks & Production Build
```bash
cd frontend
npm run typecheck       # TypeScript strict check
npm test                # Vitest + React Testing Library (10 files, 23 tests)
npm run build           # Production bundle with route-based code splitting
```

---

## Verification & Quality Metrics

- **Backend (`mvn clean verify`):** `83/83` tests passed · `0` failures · `0` errors · `0` skipped · **`0` Checkstyle violations**
- **Frontend (`npm test` / `typecheck` / `build`):** `23/23` tests passed (`10` test files) · `0` TypeScript errors · `0` build warnings
- **Bundle Optimization:** Route-based `React.lazy` + `Suspense` and `manualChunks` reduced initial entry JS by **87.6%** (`901.20 kB` → `111.87 kB` / `31.70 kB` gzip)
- **Container & DB Safety:** Multi-stage non-root backend image (`appuser`, UID `10001`), unpublished DB/backend ports in Compose, `pg_dump -Fc` / `pg_restore` verified across 27 tables

---

## Deployment

- **Zero-budget ($0/month) cloud deployment (Vercel + Render Free + Neon):** See [`docs/free-deployment.md`](docs/free-deployment.md), [`render.yaml`](render.yaml), and [`frontend/vercel.json`](frontend/vercel.json).
- **Self-hosted Docker Compose / AWS EC2 + Nginx HTTPS:** See [`docs/deployment.md`](docs/deployment.md).

---

## Known Limitations

- **PO self-approval is blocked by design:** Approving a purchase order requires a different authorized `ADMIN` user.
- **Notification event wiring:** Internal `AFTER_COMMIT` notifications are currently published for transfer dispatch and receipt events; other event types are defined but not yet wired.
- **In-memory JWT session:** Refreshing the browser clears the access token and requires signing in again (chosen to avoid `localStorage` XSS exposure).
- **Free-tier cold starts:** Render Free spins down after ~15 minutes of inactivity (30–60s wakeup).

---

## Documentation

- [Architecture Overview](docs/architecture.md)
- [Database Design Strategy](docs/database-design.md)
- [Security & RBAC Architecture](docs/security.md)
- [Zero-Budget Deployment Guide (Vercel + Render + Neon)](docs/free-deployment.md)
- [Self-Hosted Docker / EC2 Deployment Guide](docs/deployment.md)
- [Phase Checklist & Roadmap](docs/phase-checklist.md)

---

## License

Portfolio / Educational Project.

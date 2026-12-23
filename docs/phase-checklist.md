# StockFlow — Phase Checklist & Roadmap

## Phase 0: Project Architecture, Repository Structure & Environment Setup
- [x] Inspect workspace (`e:\StockFlow` — empty)
- [x] Verify installed development tools (Java 21, Maven 3.9, Node 22, npm 11, Docker 29 + Compose v5, Git 2.56, PostgreSQL 18)
- [x] Check local database port status (`postgresql-x64-18` running on port `5432`)
- [x] Create monorepo directory structure (`backend/`, `frontend/`, `infrastructure/`, `docs/`, `scripts/`, `.github/workflows/`)
- [x] Create `.gitignore` and `.env.example` (no hardcoded secrets)
- [x] Author architecture overview (`docs/architecture.md`)
- [x] Author database design strategy (`docs/database-design.md`)
- [x] Author initial `README.md` and phase checklist
- [x] Initialize Git repository and commit Phase 0 milestone
- [ ] **User review & approval to begin Phase 1**

## Phase 1: Backend Foundation, PostgreSQL, Flyway, API Standards & Swagger
- [ ] Initialize Spring Boot 3 (Java 21) Maven project in `backend/`
- [ ] Configure Checkstyle, profiles (`dev`, `test`), and env-driven properties
- [ ] Configure PostgreSQL connectivity and Flyway baseline migration
- [ ] Implement standard API response/error envelope and `GlobalExceptionHandler`
- [ ] Configure Springdoc OpenAPI / Swagger UI and health endpoint
- [ ] Add initial unit/MockMvc tests and verify `mvn test` passes

## Phase 2: Authentication, JWT & Role-Based Authorization
- [ ] Users, roles, refresh tokens Flyway migration
- [ ] Spring Security 6 stateless JWT filter chain
- [ ] Register/login/refresh/logout/me endpoints with Jakarta Validation
- [ ] RBAC enforcement for `ADMIN`, `INVENTORY_MANAGER`, `PROCUREMENT_MANAGER`, `SALES_MANAGER`
- [ ] Automated auth & security tests

## Phase 3: Product, Category, Warehouse & Inventory Management
- [ ] Catalog, warehouse, inventory balance, and stock movement tables
- [ ] CRUD APIs with search, filters, and pagination
- [ ] Transactional stock adjustments with pessimistic locking & movement ledger
- [ ] Automated unit & concurrency-oriented tests

## Phase 4: Supplier, Purchase Orders & Goods Receiving
- [ ] Supplier, PO, PO items, and goods receipt tables
- [ ] Supplier management & PO lifecycle APIs (creation does NOT change stock)
- [ ] Idempotent, transactional goods receiving updating inventory & movements
- [ ] Automated business-rule & API tests

## Phase 5: Customers, Sales Orders, Stock Reservation & Fulfilment
- [ ] Customer, SO, SO items, and stock reservation tables
- [ ] Sales order creation, confirmation with locked stock reservation, cancellation, fulfilment
- [ ] Duplicate processing prevention & zero-overselling verification
- [ ] Automated unit, integration & concurrency tests

## Phase 6: Warehouse Transfers, Analytics & Reporting
- [ ] Warehouse transfers with deadlock-safe dual-warehouse locking
- [ ] Dashboard KPIs, inventory valuation, low-stock alerts, movement feed
- [ ] Notifications and audit logging endpoints
- [ ] Automated tests

## Phase 7: React Frontend & Full Backend Integration
- [ ] Initialize React + TypeScript + Vite + Tailwind CSS in `frontend/`
- [ ] Design system, layouts, protected routes, role-aware navigation
- [ ] Dashboard and complete CRUD/workflow pages wired to backend APIs
- [ ] Loading/empty/error states, pagination, search, filters

## Phase 8: Testing, Security & Quality Assurance
- [ ] Expand backend JUnit 5 / Mockito / MockMvc coverage
- [ ] Add frontend Vitest & React Testing Library tests
- [ ] Checkstyle, lint, build, and security checklist review

## Phase 9: Docker, GitHub Actions CI/CD & AWS EC2 Deployment
- [ ] Production Dockerfiles (`backend/`, `frontend/`) and `docker-compose.yml`
- [ ] Nginx reverse proxy config in `infrastructure/`
- [ ] GitHub Actions CI/CD workflow in `.github/workflows/`
- [ ] AWS EC2 deployment & troubleshooting documentation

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
- [x] **User review & approval to begin Phase 1**

## Phase 1: Backend Foundation, PostgreSQL, Flyway, API Standards & Swagger
- [x] Initialize Spring Boot 3.4.5 (Java 21) Maven project in `backend/` under `com.stockflow`
- [x] Configure Checkstyle (`backend/checkstyle.xml`), profiles (`dev`, `test`), and env-driven `application*.yml`
- [x] Configure `docker-compose.yml` for PostgreSQL 18 on host port `5433`
- [x] Configure Flyway initial migration (`V1__init_foundation.sql` — `audit_logs` only) with `ddl-auto=validate`
- [x] Implement standard API response (`ApiResponse`, `PageResponse`, `ApiErrorResponse`, `FieldErrorDetail`) and `GlobalExceptionHandler`
- [x] Configure Springdoc OpenAPI / Swagger UI, CORS, JPA auditing, and Actuator health endpoint
- [x] Add JUnit 5 & MockMvc foundation/exception tests
- [x] Verify `mvn clean verify` passes (compilation, 14/14 tests & 0 Checkstyle violations)
- [x] Start Docker PostgreSQL 18 (`5433`) and verify live backend connectivity, Flyway `V1__init_foundation.sql` (`timestamp with time zone`), and Hibernate `ddl-auto=validate`
- [x] Verify `/actuator/health` (PostgreSQL `UP`), `/api/v1/system/status`, `/v3/api-docs`, `/swagger-ui/index.html`, and 404 `GlobalExceptionHandler` response live against PostgreSQL 18
- [x] Commit Phase 1 milestone (including UTC timezone fix for PostgreSQL 18)
- [x] **User review & approval to begin Phase 2**

## Phase 2: Authentication, JWT & Role-Based Authorization
- [x] Users, roles, `user_roles`, and `revoked_tokens` Flyway migration (`V2__auth_and_rbac.sql`; refresh tokens intentionally deferred)
- [x] Spring Security 6 stateless JWT filter chain (`SecurityConfig`, `JwtTokenService`, `JwtAuthenticationFilter`, `RestAuthenticationEntryPoint`, `RestAccessDeniedHandler`)
- [x] Register/login/logout/me endpoints with Jakarta Validation (`AuthController`, `AuthService`)
- [x] Admin-only user management (`/api/v1/users`) and audit log (`/api/v1/audit-logs`) endpoints
- [x] RBAC enforcement for `ADMIN`, `INVENTORY_MANAGER`, `PROCUREMENT_MANAGER`, `SALES_MANAGER`
- [x] Automated auth & security tests (`JwtTokenServiceTest`, `AuthServiceTest`, `AuthAndRbacIntegrationTest`; `mvn clean verify` passes 32/32 tests & 0 Checkstyle violations)
- [x] Live verification against Docker PostgreSQL 18.7 (`5433`): Flyway V2, Hibernate `ddl-auto=validate`, auth, token revocation, and RBAC
- [x] **User review & approval to begin Phase 3**

## Phase 3: Product, Category, Warehouse & Inventory Management
- [x] Catalog (`categories`, `products`), `warehouses`, `inventory_balances`, and `stock_movements` Flyway migration (`V3__product_warehouse_inventory.sql`)
- [x] Category, product, and warehouse CRUD APIs with search, filters, pagination, status toggles, and safe deletion checks
- [x] Transactional stock adjustments (`INITIAL_STOCK`, `ADJUSTMENT_IN`, `ADJUSTMENT_OUT`) with pessimistic locking (`SELECT ... FOR UPDATE`), `@Version`, idempotency key check, and immutable movement ledger
- [x] Low-stock monitoring endpoint (`/api/v1/inventory/low-stock`) comparing derived `availableQty <= reorderLevel`
- [x] RBAC enforcement across `ADMIN`, `INVENTORY_MANAGER`, `PROCUREMENT_MANAGER`, and `SALES_MANAGER`
- [x] Automated unit, integration, transaction rollback, and concurrency tests (`mvn clean verify` + 0 Checkstyle violations)
- [x] Live verification against Docker PostgreSQL 18.7 (`5433`)
- [x] **User review & approval to begin Phase 4**

## Phase 4: Supplier, Purchase Orders & Goods Receiving
- [x] Supplier, `supplier_products`, PO, PO items, goods receipt, and goods receipt items tables (`V4__supplier_procurement_goods_receipts.sql`; `stock_movements` extended with `PURCHASE_RECEIPT`)
- [x] Supplier management, supplier-product links, and PO lifecycle APIs (`DRAFT -> PENDING_APPROVAL -> APPROVED -> PARTIALLY_RECEIVED -> RECEIVED`, plus `REJECTED`/`CANCELLED`, self-approval prevention)
- [x] Idempotent, transactional goods receiving with pessimistic PO locking (`SELECT ... FOR UPDATE`), deadlock-safe item ordering, and `InventoryService.receiveStock` integration
- [x] RBAC enforcement across `ADMIN`, `PROCUREMENT_MANAGER`, `INVENTORY_MANAGER`, and `SALES_MANAGER`
- [x] Automated unit, integration, concurrency, and rollback tests (`mvn clean verify` + 0 Checkstyle violations)
- [x] Live verification against Docker PostgreSQL 18.7 (`5433`)
- [x] **User review & approval to begin Phase 5**

## Phase 5: Customers, Sales Orders, Stock Reservation & Fulfilment
- [x] Customer, `sales_orders`, `sales_order_items`, `stock_reservations`, `sales_order_history`, and `fulfilment_records` tables (`V5__customer_sales_orders_reservations.sql`; `stock_movements` extended with `SALES_FULFILMENT`)
- [x] Customer CRUD, sales order lifecycle (`DRAFT -> PENDING_CONFIRMATION -> CONFIRMED -> PARTIALLY_FULFILLED -> FULFILLED` + `CANCELLED`), and order history APIs
- [x] Atomic stock reservation on confirmation (deterministic product ID lock order, no on-hand reduction), transactional fulfilment, and cancellation releasing only outstanding reservations
- [x] Inventory reservation visibility endpoints (`/api/v1/inventory/reservations/**`)
- [x] RBAC enforcement across `ADMIN`, `SALES_MANAGER`, `INVENTORY_MANAGER`, and `PROCUREMENT_MANAGER`
- [x] Automated unit, integration, concurrency, and rollback tests (`mvn clean verify` + 0 Checkstyle violations)
- [x] Live verification against Docker PostgreSQL 18.7 (`5433`)
- [x] **User review & approval to begin Phase 6**

## Phase 6: Warehouse Transfers, Analytics & Reporting
- [x] Warehouse transfers (`warehouse_transfers`, `warehouse_transfer_items`, `transfer_history`) and `notifications` tables (`V6__transfers_analytics_notifications.sql`; `stock_movements` extended with `TRANSFER_OUT`/`TRANSFER_IN`)
- [x] Inter-warehouse transfer workflow (`DRAFT -> PENDING_APPROVAL -> APPROVED -> IN_TRANSIT -> PARTIALLY_RECEIVED -> RECEIVED`, plus `CANCELLED` restrictions) with deterministic locking and in-transit stock invariant
- [x] Database-backed analytics dashboard (`/api/v1/analytics/**`) with `BigDecimal` valuation and fulfilled-order revenue recognition
- [x] Ten business reports (`/api/v1/reports/**`) with pagination, filters, and formula-safe CSV export
- [x] Private per-user internal notifications (`/api/v1/notifications/**`) generated via `AFTER_COMMIT` events with `dedup_key` deduplication
- [x] Automated tests (`mvn clean verify` + 0 Checkstyle violations) & live verification against Docker PostgreSQL 18.7 (`5433`)
- [x] **User review & approval to begin Phase 7**

## Phase 7: React Frontend & Full Backend Integration
- [x] Initialize React 18 + TypeScript + Vite 6 + Tailwind CSS 3 in `frontend/`
- [x] Design system, collapsible sidebar layout, protected routes, role-aware navigation, in-memory JWT auth (no `localStorage`)
- [x] Dashboard, Products, Categories, Warehouses, Inventory, Suppliers, Purchase Orders, Customers, Sales Orders, Transfers, Analytics, Reports (formula-safe CSV export), Notifications, and User Management wired to real backend APIs
- [x] Loading/empty/validation/error states, pagination, search, filters, and confirmation dialogs
- [x] Vitest + React Testing Library tests, TypeScript check (`0 errors`), and production build (`vite build`) passing
- [x] **User review & approval to begin Phase 8**

## Phase 8: Production Deployment & DevOps
- [x] Production profile (`backend/src/main/resources/application-prod.yml`) with fail-fast secrets and Swagger disabled by default
- [x] Multi-stage non-root `backend/Dockerfile` and `frontend/Dockerfile` (+ `.dockerignore`)
- [x] Production `docker-compose.prod.yml` (unpublished PostgreSQL & backend ports, health checks, memory limits, log rotation)
- [x] Nginx HTTP bootstrap (`infra/nginx/nginx.http.conf`) and HTTPS/Certbot (`infra/nginx/nginx.https.conf`) configs
- [x] Placeholder production environment template (`.env.prod.example`, `.env.prod` gitignored)
- [x] Backup, restore, smoke-test, deploy, and rollback scripts (`infra/scripts/`)
- [x] GitHub Actions CI (`ci.yml`) and approval-gated GHCR/EC2 CD (`cd-ec2.yml`)
- [x] Deployment & operations documentation (`docs/deployment.md`)
- [x] Zero-budget ($0/month) cloud deployment config & guide (`render.yaml`, `frontend/vercel.json`, `docs/free-deployment.md`, Render 512 MB JVM & HikariCP tuning, dynamic `PORT`, normalized `VITE_API_BASE_URL`)
- [ ] **User manual external setup & approval before any GitHub push or cloud deployment**

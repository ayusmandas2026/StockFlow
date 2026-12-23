# StockFlow — Architecture Overview

## 1. Architectural Style: Modular Monolith

StockFlow is structured as a **modular monolith** with a single deployable Spring Boot 3 backend (`backend/`) and a single React + TypeScript SPA frontend (`frontend/`).

### Why Modular Monolith (instead of Microservices)?
- **Strong transactional integrity:** Core workflows (goods receiving, stock reservation, order fulfilment, warehouse transfers) must atomically update inventory, order states, and movement ledgers in a single PostgreSQL ACID transaction. Microservices would require distributed transactions (2PC/Sagas) with unnecessary complexity.
- **Operational simplicity:** One backend artifact, one database, straightforward Docker Compose setup, and cost-effective AWS EC2 deployment.
- **Clear domain boundaries:** Packages and layers enforce separation of concerns so modules can be reasoned about, tested independently, and extracted later if genuine scaling pressure ever emerges.

## 2. Backend Package Structure (Planned for Phase 1+)

Root package: `com.stockflow`

```text
backend/src/main/java/com/stockflow/
├── StockFlowApplication.java
├── config/                 # OpenAPI, CORS, JPA auditing, Jackson, async/scheduling
├── security/               # SecurityFilterChain, JWT provider/filter, UserDetailsService
├── common/
│   ├── api/                # Standard ApiResponse<T>, PageResponse<T>, error envelope
│   ├── exception/          # Custom domain exceptions & GlobalExceptionHandler
│   ├── validation/         # Custom Jakarta Validation annotations & validators
│   └── audit/              # AuditLog entity, repository, service & helpers
├── auth/                   # User, Role, auth controller/service/DTOs
├── catalog/                # Product, Category (Phase 3)
├── supplier/               # Supplier, SupplierProduct (Phase 4)
├── warehouse/              # Warehouse (Phase 3)
├── inventory/              # InventoryBalance, StockMovement, locking & adjustment services (Phase 3)
├── procurement/            # PurchaseOrder, PurchaseOrderItem, GoodsReceipt, GoodsReceiptItem (Phase 4)
├── sales/                  # Customer, SalesOrder, SalesOrderItem, SalesOrderHistory, FulfilmentRecord (Phase 5)
├── transfer/               # WarehouseTransfer, WarehouseTransferItem, TransferHistory (Phase 6)
├── analytics/              # KPI aggregations, reports & formula-safe CSV export (Phase 6)
└── notification/           # Private per-user internal notifications with AFTER_COMMIT events (Phase 6)
```

Inside each domain module, strict layered separation is maintained:
- `controller/` — REST controllers, request validation, HTTP status codes, OpenAPI annotations.
- `service/` — Business logic, transaction boundaries (`@Transactional`), locking, orchestration.
- `repository/` — Spring Data JPA repositories & JPQL/native queries.
- `entity/` — JPA entities extending common auditing base classes.
- `dto/` — Immutable Java `record` or class DTOs for API boundaries (never expose entities).
- `mapper/` — Explicit, testable mappers between entities and DTOs (no reflection magic needed).

### Key Technical Decisions & Trade-offs

| Decision | Choice | Rationale & Trade-off |
|---|---|---|
| Dependency Injection | Constructor injection (`final` fields) | Guarantees required dependencies at instantiation, simplifies unit testing without Spring context. |
| API Contract | Versioned REST under `/api/v1/...` | Clean evolution path; consistent envelope for errors (`ProblemDetail`/standard error DTO). |
| Monetary Values | `BigDecimal` (`NUMERIC(19,4)` in DB) | Eliminates floating-point rounding bugs. |
| Timestamps | `Instant` in Java (`TIMESTAMPTZ` in PostgreSQL) | Unambiguous UTC storage; frontend formats into user's local timezone. |
| Concurrency Control | Pessimistic write lock (`SELECT ... FOR UPDATE`) on `inventory_balances` + `@Version` optimistic lock | Guarantees zero overselling under concurrent order confirmation, reservation, receiving, and transfers. Slight lock contention on hot SKUs is acceptable and far safer than silent race conditions. |
| Schema Migrations | Flyway (`V1__...sql`, `V2__...sql`) with `ddl-auto=validate` | Reproducible, version-controlled schema; prevents accidental Hibernate schema drift. |
| Authentication | Stateless JWT (access token + refresh token) with Spring Security RBAC | Fits SPA + REST APIs cleanly. Role enforcement happens at endpoint level via `@PreAuthorize` and `SecurityFilterChain`. |
| Mapping | Explicit hand-written mappers | Zero extra annotation-processor friction, crystal-clear diffs, easy debugging. Can revisit MapStruct only if boilerplate becomes excessive. |

## 3. Role-Based Access Control (RBAC) Matrix

| Capability | ADMIN | INVENTORY_MANAGER | PROCUREMENT_MANAGER | SALES_MANAGER |
|---|:---:|:---:|:---:|:---:|
| User & role management | Full | — | — | — |
| Audit logs | Read | Read (stock) | Read (PO) | Read (SO) |
| Products & categories | Full | Full | Read | Read |
| Warehouses | Full | Full | Read | Read |
| Inventory & adjustments | Full | Full | Read | Read |
| Warehouse transfers | Full | Full | — | — |
| Suppliers | Full | Read | Full | — |
| Purchase orders & goods receipt | Full | Receive/Read | Full | — |
| Customers | Full | — | — | Full |
| Sales orders & fulfilment | Full | Fulfil/Read | — | Full |
| Analytics & dashboard | Full | Inventory KPIs | Procurement KPIs | Sales KPIs |

## 4. Core Business Rules & Invariants

1. Product `sku` must be globally unique.
2. Stock quantities (`on_hand_qty`, `reserved_qty`) must never be negative; `reserved_qty <= on_hand_qty`.
3. Available stock is always `available_qty = on_hand_qty - reserved_qty`.
4. Creating a purchase order **does not** increase stock.
5. Receiving goods against a PO runs inside a single database transaction and updates both `inventory_balances` and `stock_movements`.
6. Duplicate goods receipt (e.g., receiving more than ordered or replaying the same idempotency key) is rejected.
7. Confirming a sales order validates available stock under lock and reserves stock to prevent overselling.
8. Every stock change (receipt, adjustment, reservation release/fulfilment, transfer out/in) creates an immutable `stock_movements` record.
9. Duplicate order processing / invalid state transitions are rejected via explicit state machines and database constraints.

## 5. Frontend Architecture (Planned for Phase 7+)

```text
frontend/src/
├── api/            # Axios/Fetch client, JWT interceptor, typed API modules
├── components/     # Reusable UI primitives (DataTable, Modal, Badge, Form controls)
├── layouts/        # AppShell (Sidebar, Topbar, Breadcrumbs), AuthLayout
├── features/       # Domain modules matching backend (auth, dashboard, products, inventory, ...)
├── hooks/          # Custom hooks (useAuth, useDebounce, usePagination)
├── routes/         # React Router config with ProtectedRoute & role guards
├── types/          # Shared TypeScript interfaces/DTOs
└── utils/          # Currency, date, formatting helpers
```

### Design Direction
Clean, high-signal enterprise SaaS interface:
- Cohesive neutral slate palette with a restrained indigo/blue primary accent and semantic status badges (`SUCCESS`, `WARNING`, `DANGER`, `INFO`).
- Responsive sidebar layout with global search, role indicator, and notification bell.
- Dashboard featuring KPI cards (inventory value, total products, pending POs, open SOs), low-stock alerts table, and recent stock movement feed.
- Every data view includes loading skeletons, empty states, error boundaries/messages, search, filters, and server-side pagination.

## 6. Deployment Architecture (Planned for Phase 9)

```text
Internet ──► Nginx (Reverse Proxy, TLS)
                ├── /api/*  ──► Spring Boot Container (port 8080)
                └── /*      ──► Static React Build (Nginx)
                                      │
                                      ▼
                            PostgreSQL Container (internal Docker network, named volume)
```

Hosted on AWS EC2 with Docker Compose, environment secrets injected at runtime (never baked into images), and automated build/test CI via GitHub Actions.

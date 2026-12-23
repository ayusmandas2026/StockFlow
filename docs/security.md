# StockFlow — Security Architecture & RBAC (Phase 2)

## 1. Overview

StockFlow uses **Spring Security 6** with stateless **HS256 JWT** authentication (`jjwt` 0.12.6), **BCrypt** password hashing, database-backed token revocation by `jti`, method-level **RBAC** (`@EnableMethodSecurity`), and immutable security audit logging in `audit_logs`.

> **Design Note:** Refresh tokens are intentionally excluded in Phase 2 until a refresh token rotation and threat model is formally approved.

## 2. Authentication Flow

1. **Registration** (`POST /api/v1/auth/register`)
   - Public endpoint with Jakarta Validation (`fullName`, `email`, `password` length 8–72).
   - Email is trimmed and normalized to lowercase.
   - Always assigns the default least-privilege role (`SALES_MANAGER`).
   - Records `AUTH_REGISTER` in `audit_logs`.
2. **Sign-in** (`POST /api/v1/auth/login`)
   - Public endpoint; validates email and BCrypt password hash.
   - Invalid credentials return `401 UNAUTHORIZED` (`AUTH_LOGIN_FAILURE` audited).
   - Deactivated accounts (`enabled = false`) return `403 FORBIDDEN` (`AUTH_LOGIN_DISABLED` audited).
   - Valid active accounts receive a signed Bearer JWT containing `jti`, `iss`, `sub` (email), `uid` (user ID), `roles`, `iat`, and `exp` (`AUTH_LOGIN_SUCCESS` audited).
3. **Request Authentication** (`JwtAuthenticationFilter`)
   - Extracts `Authorization: Bearer <token>`.
   - Validates signature, issuer, expiration, and required claims (`jti`, `sub`, `exp`).
   - Rejects tokens whose `jti` exists in `revoked_tokens`.
   - Loads current user details from PostgreSQL via `CustomUserDetailsService` and rejects disabled accounts.
4. **Sign-out / Revocation** (`POST /api/v1/auth/logout`)
   - Authenticated endpoint; persists the active token's `jti`, `user_id`, and `expires_at` into `revoked_tokens`.
   - Subsequent requests presenting that token return `401 UNAUTHORIZED`.
   - Records `AUTH_LOGOUT` in `audit_logs`.
5. **Current Profile** (`GET /api/v1/auth/me`)
   - Returns the authenticated user's profile (`UserResponse`) without exposing `password_hash`.

## 3. Roles & Access Control Matrix

Four roles are seeded by Flyway `V2__auth_and_rbac.sql`:

| Role | Intended Domain Scope |
|---|---|
| `ADMIN` | Full system administration, user/role management, audit log inspection |
| `INVENTORY_MANAGER` | Catalog, warehouses, inventory balances, adjustments, transfers (Phase 3+) |
| `PROCUREMENT_MANAGER` | Suppliers, purchase orders, goods receiving (Phase 4+) |
| `SALES_MANAGER` | Customers, sales orders, stock reservations, fulfilment (Phase 5+) |

### Endpoint Authorization (Phase 2)

| Endpoint | Access |
|---|---|
| `POST /api/v1/auth/register` | Public |
| `POST /api/v1/auth/login` | Public |
| `GET /api/v1/system/status` | Public |
| `GET /actuator/health/**` | Public |
| `/v3/api-docs/**`, `/swagger-ui/**`, `/swagger-ui.html` | Public |
| `POST /api/v1/auth/logout` | Any authenticated user |
| `GET /api/v1/auth/me` | Any authenticated user |
| `GET /api/v1/users`, `GET /api/v1/users/{id}`, `POST /api/v1/users`, `PATCH /api/v1/users/{id}/status`, `PUT /api/v1/users/{id}/roles` | `ADMIN` only |
| `GET /api/v1/audit-logs` | `ADMIN` only |

Unauthenticated requests receive a structured `401 UNAUTHORIZED` `ApiErrorResponse` via `RestAuthenticationEntryPoint`. Insufficient privileges return a structured `403 FORBIDDEN` `ApiErrorResponse` via `RestAccessDeniedHandler` or `GlobalExceptionHandler`.

## 4. Configuration & Secret Handling

All security settings are environment-driven in `application.yml` with no hardcoded production secrets:

| Variable | Purpose | Default |
|---|---|---|
| `JWT_SECRET` | Base64-encoded HMAC-SHA256 key (minimum 256 bits / 32 bytes). Required at startup. | *(none — fails fast)* |
| `JWT_ISSUER` | Expected `iss` claim | `stockflow-api` |
| `JWT_ACCESS_TOKEN_EXPIRATION_MS` | Access token TTL in milliseconds | `3600000` (1 hour) |
| `APP_BOOTSTRAP_ADMIN_EMAIL` | Optional initial `ADMIN` email (created if absent) | *(empty — skipped)* |
| `APP_BOOTSTRAP_ADMIN_PASSWORD` | Optional initial `ADMIN` password | *(empty — skipped)* |
| `APP_BOOTSTRAP_ADMIN_NAME` | Optional initial `ADMIN` display name | `System Administrator` |

Generate a secret locally with:

```bash
openssl rand -base64 48
```

## 5. Additional Protections

- CSRF is disabled because the API is strictly stateless and authenticates via `Authorization` headers (no session cookies).
- `SessionCreationPolicy.STATELESS` prevents HTTP session creation.
- Administrators cannot deactivate their own account (`422 BUSINESS_RULE_VIOLATION`).
- `password_hash` is never serialized in any API response DTO.
- `application-test.yml` uses a clearly marked test-only signing key that is never loaded in `dev` or production profiles.
- Notifications (`/api/v1/notifications/**`) are strictly scoped to the authenticated principal's `userId`; even `ADMIN` cannot read or mutate another user's notifications.
- CSV report exports (`/api/v1/reports/**?format=csv`) neutralize formula injection by prefixing values starting with `=`, `+`, `-`, `@`, `\t`, or `\r` with `'`.

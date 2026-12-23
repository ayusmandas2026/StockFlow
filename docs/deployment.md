# StockFlow — Production Deployment & Operations Guide

> **Placeholder domain:** `stockflow.example.com` is used throughout this guide and configs. Replace it with your real domain before issuing TLS certificates or deploying to AWS EC2.

## 1. Architecture Overview

```text
Internet
  │  80/tcp (ACME / 301 redirect) & 443/tcp (TLS 1.2/1.3)
  ▼
Nginx (reverse proxy + static React SPA + TLS)
  ├── /             → /usr/share/nginx/html (React Vite build)
  ├── /api/v1/      → http://backend:8080/api/v1/
  └── /actuator/    → 404 (blocked externally)
        │
        ▼  internal Docker network (stockflow-prod-net)
Spring Boot Backend (Java 21, non-root appuser, profile=prod, port 8080 unpublished)
        │
        ▼  internal Docker network (stockflow-prod-net)
PostgreSQL 18 (port 5432 unpublished, named volume stockflow_pgdata_prod)
```

## 2. Files Added for Production Deployment

- `backend/src/main/resources/application-prod.yml` — fail-fast env-driven config (no default `DB_PASSWORD` or `JWT_SECRET`, Swagger/OpenAPI disabled by default, `ddl-auto: validate`, `forward-headers-strategy: framework`).
- `backend/Dockerfile` & `backend/.dockerignore` — multi-stage build (`maven:3.9.9-eclipse-temurin-21` → `eclipse-temurin:21-jre-alpine`), non-root `appuser` (UID `10001`), Actuator readiness `HEALTHCHECK`.
- `frontend/Dockerfile`, `frontend/.dockerignore`, `frontend/nginx.default.conf` — multi-stage build (`node:22-alpine` with `VITE_API_BASE_URL=/api/v1` → `nginx:1.27-alpine`).
- `docker-compose.prod.yml` — production stack (`postgres`, `backend`, `nginx`) with unpublished DB/backend ports, health checks, memory limits, and JSON log rotation (`10m` × `5`).
- `infra/nginx/nginx.http.conf` — HTTP bootstrap config (local testing & initial Certbot HTTP-01 challenge).
- `infra/nginx/nginx.https.conf` — production TLS 1.2/1.3 config with HSTS, CSP, security headers, ACME webroot, and `/actuator` + Swagger blocks.
- `.env.prod.example` — placeholder-only environment template (never commit `.env.prod`).
- `infra/scripts/` — `backup-postgres.sh`, `restore-postgres.sh`, `smoke-test.sh`, `deploy.sh`, `rollback.sh`.
- `.github/workflows/ci.yml` — PR/push backend verify, frontend checks, Compose config validation, and Docker build validation.
- `.github/workflows/cd-ec2.yml` — manual/tag-gated GHCR image publishing (`sha-<short>` and `v*.*.*`) and GitHub Environment (`production`) approval-gated EC2 deploy.

## 3. EC2 Provisioning (Ubuntu 24.04 LTS)

1. Launch a `t3.small` (2 vCPU, 2 GiB RAM; `t3.medium` recommended if running heavy analytics) with **Ubuntu 24.04 LTS** and a 30 GiB encrypted `gp3` EBS volume.
2. Configure the **Security Group**:
   - Inbound `80/tcp` from `0.0.0.0/0` (HTTP / ACME)
   - Inbound `443/tcp` from `0.0.0.0/0` (HTTPS)
   - Inbound `22/tcp` from **your IP only** (or prefer AWS SSM Session Manager)
   - Do **not** open `5432`, `5433`, or `8080`.
3. Install Docker Engine and Compose plugin:
   ```bash
   sudo apt-get update
   sudo apt-get install -y ca-certificates curl
   curl -fsSL https://get.docker.com | sudo sh
   sudo usermod -aG docker "$USER"
   ```
4. Create deployment directories:
   ```bash
   sudo mkdir -p /opt/stockflow/backups /opt/stockflow/state
   sudo chown -R "$USER:$USER" /opt/stockflow
   ```

## 4. Environment & Secrets Setup

Copy `.env.prod.example` to `/opt/stockflow/.env.prod`, restrict permissions, and fill in real values:

```bash
cp .env.prod.example /opt/stockflow/.env.prod
chmod 600 /opt/stockflow/.env.prod
# Generate a strong JWT secret (48 random bytes, Base64):
openssl rand -base64 48
```

Startup **fails fast** if `POSTGRES_PASSWORD`, `JWT_SECRET`, or `CORS_ALLOWED_ORIGINS` is missing.

## 5. First-Time HTTPS Setup (Let's Encrypt / Certbot)

1. Replace `stockflow.example.com` in `infra/nginx/nginx.http.conf`, `infra/nginx/nginx.https.conf`, and `.env.prod`.
2. Start the stack with HTTP bootstrap config:
   ```bash
   NGINX_CONF=./infra/nginx/nginx.http.conf \
     docker compose -f docker-compose.prod.yml --env-file .env.prod up -d
   ```
3. Request the certificate using Certbot Webroot:
   ```bash
   docker run --rm \
     -v stockflow_certbot_www:/var/www/certbot \
     -v stockflow_certbot_conf:/etc/letsencrypt \
     certbot/certbot certonly --webroot \
     -w /var/www/certbot \
     -d stockflow.example.com \
     --email ops@stockflow.example.com --agree-tos --no-eff-email
   ```
4. Switch `.env.prod` to `NGINX_CONF=./infra/nginx/nginx.https.conf` and reload Nginx:
   ```bash
   docker compose -f docker-compose.prod.yml --env-file .env.prod up -d nginx
   ```
5. Schedule automated renewal via `cron` (twice daily):
   ```cron
   0 3,15 * * * docker run --rm -v stockflow_certbot_www:/var/www/certbot -v stockflow_certbot_conf:/etc/letsencrypt certbot/certbot renew --quiet && docker exec stockflow-prod-nginx nginx -s reload
   ```

## 6. Backups & Restoration

- Daily backup cron (retains 14 days locally; uploads to S3 if `S3_BACKUP_BUCKET` is set):
  ```cron
  0 2 * * * cd /opt/stockflow && ENV_FILE=/opt/stockflow/.env.prod ./infra/scripts/backup-postgres.sh >> /opt/stockflow/backups/backup.log 2>&1
  ```
- Restore (requires `--confirm` flag and verifies `.sha256` checksum):
  ```bash
  ./infra/scripts/restore-postgres.sh /opt/stockflow/backups/stockflow_stockflow_YYYYMMDDTHHMMSSZ.dump --confirm
  ```

## 7. Deployment, Smoke Tests & Rollback

- Deploy a pinned immutable SHA tag:
  ```bash
  ENV_FILE=/opt/stockflow/.env.prod ./infra/scripts/deploy.sh sha-<short-sha>
  BASE_URL=https://stockflow.example.com ./infra/scripts/smoke-test.sh
  ```
- Roll back application containers to the previous recorded tag:
  ```bash
  ENV_FILE=/opt/stockflow/.env.prod ./infra/scripts/rollback.sh
  ```

> **Database migration rollback policy:** `rollback.sh` reverts **only** the `backend` and `nginx` container images—it does **not** undo Flyway migrations. Always author **expand-and-contract** (backward-compatible) migrations so the previous application version can run safely against the newer schema. If a destructive migration fails, restore the pre-deploy `pg_dump` backup using `restore-postgres.sh`.

## 8. GitHub Actions CI/CD Secrets

Configure these secrets inside the GitHub **`production`** Environment (with required reviewers enabled):
- `EC2_HOST` — EC2 public IP or DNS name
- `EC2_USER` — SSH user (e.g., `ubuntu`)
- `EC2_SSH_KEY` — private SSH key for deployment
- `GHCR_READ_USER` — GitHub username/bot with `read:packages`
- `GHCR_READ_TOKEN` — personal access token with `read:packages`

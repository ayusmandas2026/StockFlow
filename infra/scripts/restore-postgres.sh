#!/usr/bin/env bash
set -euo pipefail

# ==============================================================================
# StockFlow — PostgreSQL Restore Script
# Requires explicit --confirm flag to prevent accidental overwrites.
# Usage: ./infra/scripts/restore-postgres.sh <backup.dump> --confirm
# ==============================================================================

if [[ $# -lt 2 || "${2}" != "--confirm" ]]; then
  echo "Usage: $0 <path-to-backup.dump> --confirm" >&2
  exit 1
fi

BACKUP_FILE="$1"
if [[ ! -f "${BACKUP_FILE}" ]]; then
  echo "ERROR: Backup file not found: ${BACKUP_FILE}" >&2
  exit 1
fi

if [[ -f "${BACKUP_FILE}.sha256" ]]; then
  echo "Verifying SHA-256 checksum..."
  sha256sum -c "${BACKUP_FILE}.sha256"
fi

ENV_FILE="${ENV_FILE:-.env.prod}"
if [[ -f "${ENV_FILE}" ]]; then
  set -a
  # shellcheck disable=SC1090
  source "${ENV_FILE}"
  set +a
fi

CONTAINER="${POSTGRES_CONTAINER:-stockflow-prod-postgres}"
DB_NAME="${POSTGRES_DB:-stockflow}"
DB_USER="${POSTGRES_USER:-stockflow_user}"

echo "[$(date -u +%FT%TZ)] Restoring ${BACKUP_FILE} into ${DB_NAME} (${CONTAINER})..."
docker exec -i "${CONTAINER}" pg_restore \
  -U "${DB_USER}" \
  -d "${DB_NAME}" \
  --clean \
  --if-exists \
  --no-owner \
  --no-acl \
  --single-transaction < "${BACKUP_FILE}"

echo "[$(date -u +%FT%TZ)] Restore completed. Verify schema and restart backend if needed."

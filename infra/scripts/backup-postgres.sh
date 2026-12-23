#!/usr/bin/env bash
set -euo pipefail

# ==============================================================================
# StockFlow — PostgreSQL Compressed Backup Script (cron-ready)
# Usage: ENV_FILE=.env.prod ./infra/scripts/backup-postgres.sh
# ==============================================================================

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
BACKUP_DIR="${BACKUP_DIR:-/opt/stockflow/backups}"
RETENTION_DAYS="${BACKUP_RETENTION_DAYS:-14}"
TIMESTAMP="$(date -u +%Y%m%dT%H%M%SZ)"
BACKUP_FILE="${BACKUP_DIR}/stockflow_${DB_NAME}_${TIMESTAMP}.dump"

mkdir -p "${BACKUP_DIR}"
chmod 700 "${BACKUP_DIR}"

echo "[$(date -u +%FT%TZ)] Starting backup of ${DB_NAME} from ${CONTAINER}..."
docker exec -i "${CONTAINER}" pg_dump -U "${DB_USER}" -d "${DB_NAME}" -Fc --no-owner --no-acl > "${BACKUP_FILE}"
sha256sum "${BACKUP_FILE}" > "${BACKUP_FILE}.sha256"
chmod 600 "${BACKUP_FILE}" "${BACKUP_FILE}.sha256"

# Optional off-host upload to AWS S3 (only when explicitly configured)
if [[ -n "${S3_BACKUP_BUCKET:-}" ]]; then
  echo "[$(date -u +%FT%TZ)] Uploading backup to s3://${S3_BACKUP_BUCKET}/postgres/..."
  aws s3 cp "${BACKUP_FILE}" "s3://${S3_BACKUP_BUCKET}/postgres/" --only-show-errors
  aws s3 cp "${BACKUP_FILE}.sha256" "s3://${S3_BACKUP_BUCKET}/postgres/" --only-show-errors
fi

# Retention cleanup
find "${BACKUP_DIR}" -name "stockflow_${DB_NAME}_*.dump*" -type f -mtime "+${RETENTION_DAYS}" -delete

echo "[$(date -u +%FT%TZ)] Backup completed: ${BACKUP_FILE} ($(du -h "${BACKUP_FILE}" | cut -f1))"

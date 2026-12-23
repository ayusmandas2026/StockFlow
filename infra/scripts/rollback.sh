#!/usr/bin/env bash
set -euo pipefail

# ==============================================================================
# StockFlow — Production Rollback Script (Application Containers Only)
# Note: Rolls back backend and nginx images to the previous recorded tag.
#       Does NOT revert database schema or volume data (see docs/deployment.md
#       for Flyway forward-compatibility and backup restore procedures).
# ==============================================================================

ENV_FILE="${ENV_FILE:-.env.prod}"
COMPOSE_FILE="docker-compose.prod.yml"
STATE_DIR="${STATE_DIR:-/opt/stockflow/state}"

if [[ ! -f "${STATE_DIR}/previous_tag" ]]; then
  echo "ERROR: No previous_tag recorded in ${STATE_DIR}." >&2
  exit 1
fi

PREV_TAG="$(cat "${STATE_DIR}/previous_tag")"
echo "[$(date -u +%FT%TZ)] Rolling back to previous tag: ${PREV_TAG}..."

set -a
# shellcheck disable=SC1090
source "${ENV_FILE}"
set +a

export BACKEND_IMAGE="${BACKEND_IMAGE%:*}:${PREV_TAG}"
export FRONTEND_IMAGE="${FRONTEND_IMAGE%:*}:${PREV_TAG}"

docker compose -f "${COMPOSE_FILE}" --env-file "${ENV_FILE}" pull backend nginx
docker compose -f "${COMPOSE_FILE}" --env-file "${ENV_FILE}" up -d --remove-orphans

echo "${PREV_TAG}" > "${STATE_DIR}/current_tag"
echo "[$(date -u +%FT%TZ)] Rollback to ${PREV_TAG} completed. Run smoke-test.sh to verify."

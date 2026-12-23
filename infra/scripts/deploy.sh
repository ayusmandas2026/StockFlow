#!/usr/bin/env bash
set -euo pipefail

# ==============================================================================
# StockFlow — Production Deployment Script (EC2)
# Usage: ENV_FILE=.env.prod ./infra/scripts/deploy.sh <image-tag>
# Example: ./infra/scripts/deploy.sh sha-0842611
# ==============================================================================

TAG="${1:-}"
if [[ -z "${TAG}" ]]; then
  echo "Usage: $0 <immutable-image-tag>" >&2
  exit 1
fi

ENV_FILE="${ENV_FILE:-.env.prod}"
COMPOSE_FILE="docker-compose.prod.yml"
STATE_DIR="${STATE_DIR:-/opt/stockflow/state}"
mkdir -p "${STATE_DIR}"

# Save previous deployed tag for rollback
if [[ -f "${STATE_DIR}/current_tag" ]]; then
  cp "${STATE_DIR}/current_tag" "${STATE_DIR}/previous_tag"
fi

set -a
# shellcheck disable=SC1090
source "${ENV_FILE}"
set +a

export BACKEND_IMAGE="${BACKEND_IMAGE%:*}:${TAG}"
export FRONTEND_IMAGE="${FRONTEND_IMAGE%:*}:${TAG}"

echo "[$(date -u +%FT%TZ)] Pulling images for tag ${TAG}..."
docker compose -f "${COMPOSE_FILE}" --env-file "${ENV_FILE}" pull backend nginx

echo "[$(date -u +%FT%TZ)] Starting stack..."
docker compose -f "${COMPOSE_FILE}" --env-file "${ENV_FILE}" up -d --remove-orphans

echo "[$(date -u +%FT%TZ)] Waiting for backend health..."
for i in $(seq 1 30); do
  status="$(docker inspect --format='{{.State.Health.Status}}' stockflow-prod-backend 2>/dev/null || echo starting)"
  if [[ "${status}" == "healthy" ]]; then
    echo "Backend is healthy."
    break
  fi
  sleep 3
done

echo "${TAG}" > "${STATE_DIR}/current_tag"
echo "[$(date -u +%FT%TZ)] Deployment of ${TAG} complete."

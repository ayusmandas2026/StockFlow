#!/usr/bin/env bash
set -euo pipefail

# ==============================================================================
# StockFlow — Post-Deployment Smoke Test
# Usage: BASE_URL=https://stockflow.example.com ./infra/scripts/smoke-test.sh
# ==============================================================================

BASE_URL="${BASE_URL:-http://127.0.0.1:80}"
PASS=0
FAIL=0

check() {
  local name="$1"
  local expected="$2"
  local actual="$3"
  if [[ "${actual}" == "${expected}" ]]; then
    echo "PASS: ${name} (HTTP ${actual})"
    PASS=$((PASS + 1))
  else
    echo "FAIL: ${name} (expected HTTP ${expected}, got HTTP ${actual})"
    FAIL=$((FAIL + 1))
  fi
}

# 1. Nginx internal health endpoint
code="$(curl -sS -o /dev/null -w '%{http_code}' "${BASE_URL}/nginx-health")"
check "Nginx health" "200" "${code}"

# 2. SPA index loads
code="$(curl -sS -o /dev/null -w '%{http_code}' "${BASE_URL}/login")"
check "SPA /login route" "200" "${code}"

# 3. Protected API rejects unauthenticated access (401)
code="$(curl -sS -o /dev/null -w '%{http_code}' "${BASE_URL}/api/v1/products")"
check "Protected API unauthenticated" "401" "${code}"

# 4. Actuator is blocked externally (404)
code="$(curl -sS -o /dev/null -w '%{http_code}' "${BASE_URL}/actuator/health")"
check "Actuator blocked externally" "404" "${code}"

# 5. Swagger UI is blocked externally (404)
code="$(curl -sS -o /dev/null -w '%{http_code}' "${BASE_URL}/swagger-ui.html")"
check "Swagger blocked externally" "404" "${code}"

echo "Summary: ${PASS} passed, ${FAIL} failed"
[[ "${FAIL}" -eq 0 ]]

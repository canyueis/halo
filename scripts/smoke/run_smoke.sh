#!/usr/bin/env bash
set -euo pipefail

# Simple smoke script to build application jar, build Docker image and start compose.
# Usage: ./scripts/smoke/run_smoke.sh

ROOT_DIR=$(cd "$(dirname "${BASH_SOURCE[0]}")/../../" && pwd)
cd "$ROOT_DIR"

echo "Building application jar..."
./gradlew downloadPluginPresets
./gradlew clean build -x check


echo "Building Docker image 'halo-smoke:local' (uses root Dockerfile)."
docker build -t halo-smoke:local -f Dockerfile .

echo "Starting docker-compose (Redis + Halo)"
docker-compose -f docs/docker-compose-smoke.yml up -d

echo "Waiting for services to warm up (sleep 40s)..."
sleep 40

echo "Performing a simple session creation request against instance A (http://localhost:8090/login) to provoke session creation"
COOKIE_JAR=$(mktemp)
set +e
curl -s -S -c "$COOKIE_JAR" -D - http://127.0.0.1:8090/login > /dev/null
CURR_EXIT=$?
set -e
if [ "$CURR_EXIT" -ne 0 ]; then
  echo "Warning: GET /login to instance A failed (curl exit $CURR_EXIT). Continue to collect logs and Redis keys." 
else
  echo "Saved cookies to $COOKIE_JAR"
  echo "Cookie file contents:"
  sed -n '1,200p' "$COOKIE_JAR" || true
fi

echo "--- halo container logs (last 200 lines) ---"
HALO_LOGS=$(docker-compose -f docs/docker-compose-smoke.yml logs --no-color --tail=200 halo || true)
echo "$HALO_LOGS"

echo
echo "Checking Redis for Spring Session keys (pattern: spring:session:sessions:*)"
# Use docker-compose exec to run redis-cli inside the redis container
if docker-compose -f docs/docker-compose-smoke.yml exec -T redis redis-cli --version > /dev/null 2>&1; then
  # verify redis ping
  echo "Checking Redis PING..."
  docker-compose -f docs/docker-compose-smoke.yml exec -T redis redis-cli PING || true

  echo "Counting Spring Session keys (pattern: spring:session:sessions:*)"
  KEY_COUNT=$(docker-compose -f docs/docker-compose-smoke.yml exec -T redis sh -c "redis-cli --scan --pattern 'spring:session:sessions:*' | wc -l" || echo 0)
  echo "Found ${KEY_COUNT} keys matching spring:session:sessions:*"
else
  echo "redis-cli not available via docker-compose exec. You can run: redis-cli -h 127.0.0.1 -p 6379 keys 'spring:session:sessions:*'"
  KEY_COUNT=0
fi

# Automated verification: check halo logs for ReactiveSessionRepository presence
echo "\n-- Automated verification --"
if echo "$HALO_LOGS" | grep -q "ReactiveSessionRepository present"; then
  echo "OK: ReactiveSessionRepository detected in halo logs."
else
  echo "WARN: ReactiveSessionRepository not detected in halo logs. Check application startup logs above."
fi

if [ "${KEY_COUNT}" -gt 0 ]; then
  echo "OK: Sessions exist in Redis (key count > 0)."
else
  echo "NOTE: Zero session keys detected in Redis. This may be expected if no login occurred."
fi

if [ -f "$COOKIE_JAR" ]; then
  echo "\nNow issue a GET to instance B (http://localhost:8091/) using the same cookie jar to demonstrate session cookie forwarding."
  HTTP_CODE=$(curl -s -S -b "$COOKIE_JAR" -o /dev/null -w "%{http_code}" http://127.0.0.1:8091/ || true)
  echo "Instance B response HTTP status: ${HTTP_CODE}"
fi

cat <<'EOF'
Smoke test finished.

If you see session keys printed above then Spring Session is writing sessions to Redis.
If you want to run a second Halo instance pointing to the same Redis, you can copy the 'halo' service in the compose
file and expose it on another host port (e.g. 8092) to verify session sharing between instances.
EOF

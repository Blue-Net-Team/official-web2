#!/usr/bin/env bash
set -euo pipefail

IMAGE="${1:-bluenet-api-migration:local}"
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
DB_NAME="bluenet-migration-validation-$$"
CLI_HISTORY="$(mktemp)"
CLI_SCHEMA="$(mktemp)"

cleanup() {
  docker rm -f "$DB_NAME" >/dev/null 2>&1 || true
  rm -f "$CLI_HISTORY" "$CLI_SCHEMA"
}
trap cleanup EXIT

(
  cd "$ROOT/src/backend"
  ./mvnw -q -Dtest=MigrationHistoryExportIntegrationTest test
)

docker run -d --name "$DB_NAME" \
  -e POSTGRES_DB=migration_cli_test \
  -e POSTGRES_USER=test \
  -e POSTGRES_PASSWORD=test \
  -p 127.0.0.1::5432 \
  pgvector/pgvector:pg17 >/dev/null

for _ in {1..60}; do
  if docker exec "$DB_NAME" pg_isready -U test -d migration_cli_test >/dev/null 2>&1; then
    break
  fi
  sleep 1
done
docker exec "$DB_NAME" pg_isready -U test -d migration_cli_test >/dev/null

DB_PORT="$(docker port "$DB_NAME" 5432/tcp | head -1 | awk -F: '{print $NF}')"
COMMON_ARGS=(
  --rm
  --add-host=host.docker.internal:host-gateway
  -e "FLYWAY_URL=jdbc:postgresql://host.docker.internal:${DB_PORT}/migration_cli_test"
  -e FLYWAY_USER=test
  -e FLYWAY_PASSWORD=test
  -e FLYWAY_LOCATIONS=filesystem:/flyway/sql
  -e FLYWAY_BASELINE_ON_MIGRATE=true
  -e FLYWAY_VALIDATE_ON_MIGRATE=true
  -e FLYWAY_OUT_OF_ORDER=false
)

docker run "${COMMON_ARGS[@]}" "$IMAGE" migrate
docker run "${COMMON_ARGS[@]}" "$IMAGE" migrate
docker run "${COMMON_ARGS[@]}" "$IMAGE" validate

docker exec "$DB_NAME" psql -U test -d migration_cli_test -At -F $'\t' -c \
  "SELECT COALESCE(version, '<null>'), description, type, script, COALESCE(checksum::text, '<null>'), success::text FROM flyway_schema_history WHERE type = 'SQL' ORDER BY installed_rank" \
  > "$CLI_HISTORY"
diff -u "$ROOT/src/backend/target/migration-java-history.tsv" "$CLI_HISTORY"

docker exec "$DB_NAME" pg_dump -U test -d migration_cli_test \
  --schema-only --no-owner --no-privileges > "$CLI_SCHEMA"
# PostgreSQL 17 pg_dump emits a random \\restrict token; it is not schema state.
diff -u \
  <(grep -vE '^\\(restrict|unrestrict) ' "$ROOT/src/backend/target/migration-java-schema.sql") \
  <(grep -vE '^\\(restrict|unrestrict) ' "$CLI_SCHEMA")

EXPECTED="$(find "$ROOT/src/migration/db" -maxdepth 1 -type f -name 'V*__*.sql' | wc -l)"
ACTUAL="$(docker exec "$DB_NAME" psql -U test -d migration_cli_test -At -c "SELECT COUNT(*) FROM flyway_schema_history WHERE type = 'SQL' AND success")"
test "$ACTUAL" -eq "$EXPECTED"

echo "Validated $ACTUAL migrations: repeat migrate, validate, Java/CLI history and schema all match."

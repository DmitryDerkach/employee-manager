#!/usr/bin/env bash
# 2026: the project in one command (Linux / macOS / Git Bash on Windows) - the same steps as CI.
#
#   ./run.sh            build and start the CRM (PostgreSQL + Tomcat in Docker): http://localhost:8080/
#   ./run.sh demo       start + three example API requests (201, 400, 404) - adds a "Demo" contact
#   ./run.sh stop       stop the containers, the contacts stay     ./run.sh reset   delete all the contacts
#   ./run.sh backup     dump the database to backups/       ./run.sh restore <file>   load such a dump back
#   ./run.sh test       backend unit tests + all aqa-framework tests on a separate test copy (8084 / 5441)
#   ./run.sh api        only the API tests        ./run.sh ui     only the UI tests (headless Chrome)
#   ./run.sh unit       only the backend unit tests (no Docker)
#
# Needs: JDK 8+ (the code is Java 8) and Docker; Chrome for the UI tests. Maven: ./mvnw downloads it.
# Busy ports: APP_PORT=8090 DB_PORT=5433 ./run.sh   (defaults 8080 / 5440; tests: TEST_APP_PORT / TEST_DB_PORT)
set -euo pipefail
ORIG_PWD="$PWD"   # "./run.sh restore <file>": the file is relative to the folder the command was typed in
cd "$(dirname "$0")"

export APP_PORT="${APP_PORT:-8080}"
export DB_PORT="${DB_PORT:-5440}"
BASE_URL="http://localhost:${APP_PORT}"
# Codespaces: Chromium from the dev container instead of Chrome
BROWSER_OPTS=()
if [ -n "${CHROME_BIN:-}" ]; then BROWSER_OPTS+=(-Dselenide.browserBinary="$CHROME_BIN"); fi
if [ -n "${CHROMEDRIVER:-}" ]; then BROWSER_OPTS+=(-Dwebdriver.chrome.driver="$CHROMEDRIVER"); fi

compose() { MSYS_NO_PATHCONV=1 docker compose "$@"; }

up() {
  echo ">>> build: mvn package (backend-app/target/employee-app.war)"
  ./mvnw -q -B package -pl backend-app -am -DskipTests
  echo ">>> docker compose up --build: PostgreSQL :${DB_PORT}, Tomcat :${APP_PORT}"
  compose up -d --build --wait >/dev/null
}

# 2026 (CRM): the tests write contacts. They run against their own copy of the stack (another compose project,
# other ports, a fresh database every time), so the real contacts are never touched; the copy is removed at the end.
test_stack() {
  export COMPOSE_PROJECT_NAME=personal-crm-test
  export APP_PORT="${TEST_APP_PORT:-8084}"
  export DB_PORT="${TEST_DB_PORT:-5441}"
  BASE_URL="http://localhost:${APP_PORT}"
  trap 'echo ">>> removing the test copy"; compose down -v >/dev/null 2>&1 || true' EXIT
  compose down -v >/dev/null 2>&1 || true
  up
}

aqa() {  # extra Maven arguments (-Dtest=...)
  ./mvnw -B test -pl aqa-framework -Dbase.url="$BASE_URL" -Dselenide.headless=true ${BROWSER_OPTS[@]+"${BROWSER_OPTS[@]}"} "$@"
}

usage() {
  sed -n '2,13p' "$0" | sed 's/^# \{0,1\}//'
}

show_running() {
  echo
  echo ">>> running: ${BASE_URL}/  (CRM)   ${BASE_URL}/swagger-ui.html  (Swagger)   stop: ./run.sh stop"
}

mode="${1:-up}"
case "$mode" in
  up)
    up
    # "|| true": with an empty database grep finds nothing and exits with 1, which pipefail would turn into a failure
    list=$(curl -s "${BASE_URL}/contacts")
    count=$(grep -o '"id":' <<< "$list" | wc -l | tr -d ' ' || true)
    echo ">>> ${count} contact(s) in the database"
    show_running
    ;;
  demo)
    up
    echo
    echo "### POST ${BASE_URL}/contacts"
    curl -s -w "\n[HTTP %{http_code}]\n" -H 'Content-Type: application/json' \
      -d '{"firstName":"Demo","lastName":"Contact","phone":"+1 555 0100","organization":"Example Inc","tags":["demo"]}' \
      "${BASE_URL}/contacts"
    echo "### POST without a first name (400)"
    curl -s -w "\n[HTTP %{http_code}]\n" -H 'Content-Type: application/json' -d '{"lastName":"B"}' "${BASE_URL}/contacts"
    echo "### GET ${BASE_URL}/contacts/999999 (404)"
    curl -s -w "\n[HTTP %{http_code}]\n" "${BASE_URL}/contacts/999999"
    show_running
    ;;
  test)
    echo ">>> backend unit tests"
    ./mvnw -B clean test -pl backend-app
    test_stack
    echo ">>> aqa-framework on ${BASE_URL}"
    aqa
    ;;
  api)  test_stack; aqa -Dtest='ContactApiTest' ;;
  ui)   test_stack; aqa -Dtest='ContactUiTest' ;;
  unit) ./mvnw -B test -pl backend-app ;;
  stop) compose down ;;
  reset)
    if [ "${2:-}" != "--yes" ]; then
      if [ ! -t 0 ]; then
        echo "reset deletes all the contacts; run it as: ./run.sh reset --yes" >&2
        exit 1
      fi
      read -r -p "Delete ALL the contacts (the database volume)? Type 'yes': " answer
      [ "$answer" = "yes" ] || { echo "Cancelled."; exit 1; }
    fi
    compose down -v
    echo ">>> the database is deleted; ./run.sh starts with an empty one"
    ;;
  backup)
    mkdir -p backups
    file="backups/crm-$(date +%Y-%m-%d_%H%M%S).sql"
    compose up -d --wait db >/dev/null 2>&1
    # --clean --if-exists: the dump drops the tables before it creates them, so restore works on a filled database
    compose exec -T db pg_dump -U postgres -d crm --clean --if-exists > "$file"
    echo ">>> saved ${file} ($(wc -c < "$file" | tr -d ' ') bytes)"
    ;;
  restore)
    file="${2:-}"
    case "$file" in /*|?:*|"") ;; *) file="${ORIG_PWD}/${file}" ;; esac
    if [ -z "${2:-}" ] || [ ! -f "$file" ]; then
      echo "usage: ./run.sh restore backups/crm-<date>.sql" >&2
      exit 1
    fi
    compose up -d --wait db >/dev/null 2>&1
    compose exec -T db psql -q -U postgres -d crm -v ON_ERROR_STOP=1 < "$file" >/dev/null
    echo ">>> restored from ${2}"
    ;;
  help|-h|--help) usage ;;
  *)
    echo "Unknown mode '$mode'." >&2
    usage >&2
    exit 1
    ;;
esac

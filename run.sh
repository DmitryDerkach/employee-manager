#!/usr/bin/env bash
# 2026: the project in one command (Linux / macOS / Git Bash on Windows) - the same steps as CI.
#
#   ./run.sh            build the WAR, start PostgreSQL + Tomcat in Docker, show the API (the app keeps running)
#   ./run.sh test       backend unit tests + all aqa-framework tests (API, UI headless, WireMock) on Docker
#   ./run.sh api        only the API tests        ./run.sh ui     only the UI tests (headless Chrome)
#   ./run.sh unit       only the backend unit tests (no Docker)
#   ./run.sh stop       stop the containers and delete the data
#
# Needs: JDK 8+ (the code is Java 8) and Docker; Chrome for the UI tests. Maven: ./mvnw downloads it.
# Busy ports: APP_PORT=8090 DB_PORT=5433 ./run.sh   (defaults 8080 / 5432)
set -euo pipefail
cd "$(dirname "$0")"

export APP_PORT="${APP_PORT:-8080}"
export DB_PORT="${DB_PORT:-5432}"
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

aqa() {  # extra Maven arguments (-Dtest=...)
  ./mvnw -B test -pl aqa-framework -Dbase.url="$BASE_URL" -Dselenide.headless=true ${BROWSER_OPTS[@]+"${BROWSER_OPTS[@]}"} "$@"
}

usage() {
  sed -n '2,11p' "$0" | sed 's/^# \{0,1\}//'
}

mode="${1:-up}"
case "$mode" in
  up)
    up
    echo
    echo "### POST ${BASE_URL}/employees"
    curl -s -w "\n[HTTP %{http_code}]\n" -H 'Content-Type: application/json' \
      -d "{\"firstName\":\"Demo\",\"lastName\":\"User\",\"email\":\"demo_$(date +%s)@example.com\",\"department\":\"QA\",\"salary\":1500}" \
      "${BASE_URL}/employees"
    echo "### POST without email (400)"
    curl -s -w "\n[HTTP %{http_code}]\n" -H 'Content-Type: application/json' -d '{"firstName":"A","lastName":"B"}' "${BASE_URL}/employees"
    echo "### GET ${BASE_URL}/employees/999999 (404)"
    curl -s -w "\n[HTTP %{http_code}]\n" "${BASE_URL}/employees/999999"
    echo
    echo ">>> running: ${BASE_URL}/  (UI)   ${BASE_URL}/swagger-ui.html  (Swagger)   stop: ./run.sh stop"
    ;;
  test)
    echo ">>> backend unit tests"
    ./mvnw -B clean test -pl backend-app
    up
    echo ">>> aqa-framework on ${BASE_URL}"
    aqa
    ;;
  api)  up; aqa -Dtest='EmployeeApiTest' ;;
  ui)   up; aqa -Dtest='EmployeeUiTest' ;;
  unit) ./mvnw -B test -pl backend-app ;;
  stop) compose down -v ;;
  help|-h|--help) usage ;;
  *)
    echo "Unknown mode '$mode'." >&2
    usage >&2
    exit 1
    ;;
esac

# Employee Manager — a pet project for Java test automation (AQA)

[![Java CI with Maven & Docker](https://github.com/DmitryDerkach/employee-manager/actions/workflows/ci.yml/badge.svg)](https://github.com/DmitryDerkach/employee-manager/actions/workflows/ci.yml)
[![Allure report](https://img.shields.io/badge/Allure-report-orange)](https://dmitryderkach.github.io/employee-manager/)
[![Quality Gate](https://sonarcloud.io/api/project_badges/measure?project=DmitryDerkach_employee-manager&metric=alert_status)](https://sonarcloud.io/project/overview?id=DmitryDerkach_employee-manager)
[![Docker Hub](https://img.shields.io/badge/Docker%20Hub-employee--manager--app-blue)](https://hub.docker.com/r/dmitryderkach/employee-manager-app)
[![Open in GitHub Codespaces](https://github.com/codespaces/badge.svg)](https://codespaces.new/DmitryDerkach/employee-manager?quickstart=1)

A small application **and the test framework around it**, built step by step in January–February 2026 to practise
the full cycle of an automation engineer: a backend with a database, a UI, API and UI tests, mocks, Docker, a CI/CD
pipeline with reports, static analysis and a security scan.

The stack follows a typical AQA vacancy on purpose: **Java 8, Spring (without Spring Boot), Hibernate, PostgreSQL,
Tomcat, TestNG, REST Assured, Selenide, Swagger**. Moving to Spring Boot is a later stage of the plan (see
[Roadmap](#roadmap)).

## Three ways to see it work

| | How | What you get |
|---|---|---|
| 📊 **The latest test report** | [**Allure on GitHub Pages**](https://dmitryderkach.github.io/employee-manager/) | Every run of the pipeline on `master` publishes the API, UI and WireMock results with history |
| ☁️ **In GitHub Codespaces** | [**Open in Codespaces**](https://codespaces.new/DmitryDerkach/employee-manager?quickstart=1) | JDK 17, Docker and Chromium in the browser. `./run.sh` starts the app (port 8080 in the *Ports* tab); `./run.sh test` runs every test |
| 💻 **On your machine** | `./run.sh` (Git Bash / Linux / macOS) or `.\run.ps1` (PowerShell) | The same with JDK 8+ and Docker. See [How to run](#how-to-run) |

## Architecture

Two Maven modules in one repository. The tests know nothing about the classes of the application: they talk to it
over HTTP and through the browser, like a real tester.

```mermaid
flowchart LR
    subgraph AQA["aqa-framework (tests)"]
        direction TB
        API["API tests<br/>TestNG + REST Assured"]
        UI["UI tests<br/>Selenide, Page Object,<br/>Page Elements (widgets)"]
        WM["WireMock<br/>a fake external service"]
    end
    subgraph APP["backend-app (WAR in Tomcat 9)"]
        direction TB
        WEB["index.html, about.html<br/>Bootstrap + fetch"]
        C["EmployeeController<br/>+ RestExceptionHandler"]
        S["EmployeeService<br/>(validation)"]
        D["EmployeeDao<br/>Hibernate"]
        C --> S --> D
    end
    DB[("PostgreSQL 15")]
    API -->|"HTTP JSON"| C
    UI -->|"browser"| WEB
    WEB -->|"fetch /employees"| C
    D --> DB
    style AQA fill:#E2ECF8,stroke:#3569A8,color:#18261C
    style APP fill:#E3F1D8,stroke:#3F7A1F,color:#18261C
```

| Layer | Classes | What it shows |
|---|---|---|
| Spring without Boot | `AppInitializer` (instead of `web.xml`), `HibernateConfig`, `WebConfig` | how Spring MVC is wired by hand: DispatcherServlet, root and servlet contexts, `@EnableWebMvc`, Swagger (springdoc) configured manually |
| Data | `Employee` (`@Entity`), `EmployeeDao` / `EmployeeDaoImpl` | Hibernate `SessionFactory`, HQL, transactions |
| Logic | `EmployeeService` / `EmployeeServiceImpl` | validation, 404 for an unknown id, 409 for a repeated email |
| Web | `EmployeeController`, `RestExceptionHandler` | REST, `ResponseEntity`, `@RestControllerAdvice` |
| Tests | `EmployeeApiTest`, `EmployeeUiTest` + `pages/*`, `WireMockLearningTest`, `EmployeeServiceImplTest` | black-box API and UI tests, Page Object + widgets, mocks, unit tests without Spring |

### The API

| Request | Answer |
|---|---|
| `GET /employees` | `200` and the list, ordered by id |
| `GET /employees/{id}` | `200` and the employee, or `404` |
| `POST /employees` with `{"firstName", "lastName", "email", "department", "salary"}` | `201 Created`, `Location: /employees/{id}` and the saved employee |
| — without a name or an email, a wrong email, a negative salary, a broken JSON | `400` |
| — an email that already exists | `409` |

Errors come as JSON: `{"status": 400, "error": "Bad Request", "message": "email is required"}`.
Swagger UI: `/swagger-ui.html`, the OpenAPI document: `/v3/api-docs`.

## Tests

| Module | Test | Kind | Count |
|---|---|---|---|
| `backend-app` | `EmployeeServiceImplTest` | unit, JUnit 5, an in-memory DAO instead of Hibernate | 13 |
| `backend-app` | `EmployeeTest` | unit, the entity | 1 |
| `aqa-framework` | `EmployeeApiTest` | API on the running app: create, read, 400 / 404 / 409 | 8 |
| `aqa-framework` | `EmployeeUiTest` | UI in Chrome: open, create through the form, menu navigation, XSS | 4 |
| `aqa-framework` | `WireMockLearningTest` | a mocked external service | 1 |

## CI/CD

`.github/workflows/ci.yml` runs on every push and pull request:

```mermaid
flowchart LR
    A["Checkstyle<br/>(fail fast)"] --> B["unit tests<br/>+ JaCoCo"]
    B --> C["mvn package<br/>employee-app.war"]
    C --> D["docker compose up --build<br/>Tomcat + PostgreSQL"]
    D --> E["aqa-framework<br/>API + UI headless + WireMock"]
    E --> F["OWASP ZAP<br/>baseline scan"]
    F --> G["SonarCloud<br/>quality + coverage"]
    G --> H["Allure report<br/>→ GitHub Pages"]
    H --> I["push to master only:<br/>image → Docker Hub"]
    style I fill:#FBF1DC,stroke:#B9831A,color:#18261C
```

- The image is built from the WAR of the same commit, tested, and only then published to Docker Hub.
- ZAP opens or updates the issue "ZAP Scan Baseline Report" with its findings (missing security headers and similar).
- Secrets (`SONAR_TOKEN`, `DOCKERHUB_USERNAME`, `DOCKERHUB_TOKEN`) live in the repository settings, not in the code.

## Roadmap

The project follows a written plan. Done so far:

| Stage | Status |
|---|---|
| 1. Backend core: Spring (no Boot) + Hibernate + PostgreSQL, REST | ✅ |
| 2. API testing framework: TestNG + REST Assured | ✅ |
| 3. Frontend (legacy MVP): HTML + JS + Bootstrap, modal window | ✅ |
| 4. UI automation and documentation: Selenide, Page Object, Page Elements, Swagger | ✅ |
| 5. Containerization: Dockerfile, Docker Compose | ✅ (Testcontainers did not work with Java 8 on Windows; the attempt is kept in the branch `application-variant-N1`) |
| 6. CI/CD: Checkstyle + Allure, GitHub Actions, Allure on Pages, SonarCloud, Docker Hub, OWASP ZAP | ✅ |
| 2026 clean-up: validation and error codes, XSS, the pipeline tests the built image | ✅ |
| 7. Modernization: Spring Boot, Flyway / Liquibase | next |
| Mobile: an Android app (AgroMonitor) + Appium tests in `aqa-framework`, an emulator in CI | planned |
| 8–9. Modern frontend (React, PWA), Kubernetes; contract tests (Pact), microservices | planned |

## How to run

**You need:** JDK 8 or newer and Docker; Chrome for the UI tests. Maven is not needed: `./mvnw` downloads it.

```bash
./run.sh            # Git Bash on Windows, Linux, macOS
```

```powershell
.\run.ps1           # Windows PowerShell 5.1 or PowerShell 7
```

`./run.sh` builds the WAR, starts PostgreSQL and Tomcat in Docker and sends three requests (201, 400, 404). The
application keeps running on <http://localhost:8080/>.

| Command | What it does |
|---|---|
| `./run.sh` | build + start + three example requests |
| `./run.sh test` | backend unit tests, then all `aqa-framework` tests on the running containers |
| `./run.sh api` / `./run.sh ui` | only the API tests / only the UI tests (headless) |
| `./run.sh unit` | only the backend unit tests, no Docker |
| `./run.sh stop` | stop the containers and delete the data |
| `./run.sh help` | this list |

Ports 8080 and 5432 busy (a local Tomcat or PostgreSQL): `APP_PORT=8090 DB_PORT=5433 ./run.sh`
(PowerShell: `$env:APP_PORT = "8090"; $env:DB_PORT = "5433"; .\run.ps1`).

### In an IDE

Run `backend-app` on a local Tomcat 9 with the application context `/` (the IDE way of the first stages): set
`JDBC_URL`, `JDBC_USER`, `JDBC_PASSWORD` for your PostgreSQL (without them: `localhost:5432/postgres`,
`postgres`/`postgres`). The tests take the address from `-Dbase.url=...` (default `http://localhost:8080`).

### Without the scripts

```bash
./mvnw package -pl backend-app -am -DskipTests      # backend-app/target/employee-app.war
docker compose up -d --build --wait                 # Tomcat :8080, PostgreSQL :5432
./mvnw test -pl aqa-framework -Dselenide.headless=true
docker compose down -v
```

## 2026 clean-up

**Bugs**
- **Stored XSS.** `index.html` put the data into `innerHTML` as it was: an employee named
  `<img src=x onerror=alert(1)>` ran a script in the browser of everybody who opened the page. The values are
  escaped now; the UI test `testHtmlInANameIsShownAsText` checks it.
- **The pipeline did not test its own commit.** `docker-compose.yml` had `build: .` commented out, so
  `docker compose up --build` pulled `latest` from Docker Hub: the E2E tests and ZAP checked the previous release,
  and the new image was published without being tested. The image is built from the commit again.
- **No validation:** a missing email or name, or a repeated email, failed in the database with **500**; a negative
  salary was saved; `GET /employees/{unknown}` answered 200 with an empty body; `POST` answered 200 without the
  new id. Now 400 / 409 / 404 / 201 with a JSON explanation. The API test that expected 500 pinned the bug; it
  expects 400 now, and six more negative tests were added.
- The UI test "the new employee is the last row" depended on the order PostgreSQL returned the rows in:
  `order by id` now.
- **A flaky UI test.** `testCanCreateEmployeeViaUi` failed in about 1 of 8 runs: it typed into the form while the
  Bootstrap modal was still fading in, the first field was sometimes lost, the page refused a form without a name
  and the window stayed open. `EmployeeModal.fillForm` now waits for the end of the animation (16 runs out of 16 green).
- Every push to `pipe-check` and every pull request overwrote `latest` on Docker Hub; now only `master` publishes.

**Security and dependencies**
- The personal local database password removed from `docker-compose.yml` and `HibernateConfig` (one variable
  `DB_PASSWORD`, default `postgres`; the commented-out first version of the data source removed).
- PostgreSQL JDBC 42.6.0 → 42.7.14 (CVE-2024-1597), Spring 5.3.30 → 5.3.39, Jackson 2.15.2 → 2.21.8; the base
  image `tomcat:9.0-jdk8-openjdk` (no longer updated) → `tomcat:9.0-jdk8-temurin`.
- GitHub Actions updated to current releases, the Allure action pinned to a version (was `@master`), the report
  published only for pushes, `master` no longer listed twice in the triggers.

**Infrastructure**
- `run.sh` / `run.ps1`, Maven Wrapper, GitHub Codespaces (Docker + Chromium), the database healthcheck
  (the app waits for it).
- Unit tests of the business rules (13), more API tests (6) and the XSS UI test.
- `.idea/` and an empty file `dummy` removed from git; `/* Описание (2026): ... */` above the classes.
- The commits made on a second computer were recorded under that computer's git identity; their author was set to
  mine (dates and content unchanged).

## Known issues

- Java 8 and Spring 5.3 are old and no longer get free updates; that is the point of the first stages (the stack
  of the vacancy). Spring Boot is the next stage.
- springdoc stays on 1.6.15, the version the manual Swagger setup without Spring Boot (`WebConfig`) was made for.
- The tests write into the same database as the running application and do not clean up; unique emails come from
  timestamps.
- Testcontainers is not used on `master` (see the branch `application-variant-N1`).
- SonarCloud coverage counts only the unit tests: the code that runs inside Docker during the E2E tests is not
  measured.

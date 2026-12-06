# Personal CRM (formerly Employee Manager) — a Java test automation project, final version

[![Java CI with Maven & Docker](https://github.com/DmitryDerkach/personal-crm/actions/workflows/ci.yml/badge.svg)](https://github.com/DmitryDerkach/personal-crm/actions/workflows/ci.yml)
[![Allure report](https://img.shields.io/badge/Allure-report-orange)](https://dmitryderkach.github.io/personal-crm/)
[![Quality Gate](https://sonarcloud.io/api/project_badges/measure?project=DmitryDerkach_employee-manager&metric=alert_status)](https://sonarcloud.io/project/overview?id=DmitryDerkach_employee-manager)
[![Docker Hub](https://img.shields.io/badge/Docker%20Hub-employee--manager--app-blue)](https://hub.docker.com/r/dmitryderkach/employee-manager-app)
[![Open in GitHub Codespaces](https://github.com/codespaces/badge.svg)](https://codespaces.new/DmitryDerkach/personal-crm?quickstart=1)

> **Project status: completed (December 2026).** No new features are planned here. The next stages of the plan
> (Spring Boot, Flyway, React / PWA, Kubernetes, Pact, mobile) move to a new project — see [Roadmap](#roadmap).
>
> **Renamed (December 2026):** the repository was `employee-manager`; old GitHub links redirect here. The Docker
> image `dmitryderkach/employee-manager-app`, the SonarCloud project key and the Maven artifact ids keep the old
> name on purpose, so the image tags and the analysis history stay in one place.

A small application **and the test framework around it**. It was built step by step in January–February 2026 as
**Employee Manager**, a pet project to practise the full cycle of an automation engineer: a backend with a
database, a UI, API and UI tests, mocks, Docker, a CI/CD pipeline with reports, static analysis and a security scan.

The final version (December 2026) turned the demo into something I use: a **personal address book / tiny CRM** —
contacts with tags and notes, a journal of calls, messages and meetings, search and a CSV export. The frame stayed
the same: **Java 8, Spring (without Spring Boot), Hibernate, PostgreSQL, Tomcat, TestNG, REST Assured, Selenide,
Swagger** — the stack of a typical AQA vacancy, chosen on purpose.

## What it does

| | |
|---|---|
| 📇 **Contacts** | first name (the only required field), last name, phone, email, organization, notes |
| 🏷️ **Tags** | any words instead of a fixed status: `family`, `doctor`, `work`… A filter in the list |
| 📒 **Journal** | in the card of a contact: 📞 call, 💬 message, 🤝 meeting, 📝 other — a date and a note. The list shows "last contact: 5 days ago" |
| 🔎 **Search** | by any part of a name, phone, email, organization or the notes |
| ⬇️ **CSV export** | every contact in one file that opens in Excel or Google Sheets (a backup you can read) |
| 💾 **The data stays** | the database lives in a Docker volume: stopping, restarting or rebuilding keeps the contacts |

## Three ways to see it work

| | How | What you get |
|---|---|---|
| 📊 **The latest test report** | [**Allure on GitHub Pages**](https://dmitryderkach.github.io/personal-crm/) | Every run of the pipeline on `master` publishes the API, UI and WireMock results with history |
| ☁️ **In GitHub Codespaces** | [**Open in Codespaces**](https://codespaces.new/DmitryDerkach/personal-crm?quickstart=1) | JDK 17, Docker and Chromium in the browser. `./run.sh demo` runs on start (port 8080 in the *Ports* tab); `./run.sh test` runs every test |
| 💻 **On your machine** | `./run.sh` (Git Bash / Linux / macOS) or `.\run.ps1` (PowerShell) | The CRM on <http://localhost:8080/> with JDK 8+ and Docker. See [How to run](#how-to-run) |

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
        C["ContactController<br/>+ RestExceptionHandler"]
        S["ContactService<br/>(validation, rules)"]
        D["ContactDao, InteractionDao<br/>Hibernate"]
        C --> S --> D
    end
    DB[("PostgreSQL 15<br/>volume crm-data")]
    API -->|"HTTP JSON"| C
    UI -->|"browser"| WEB
    WEB -->|"fetch /contacts"| C
    D --> DB
    style AQA fill:#E2ECF8,stroke:#3569A8,color:#18261C
    style APP fill:#E3F1D8,stroke:#3F7A1F,color:#18261C
```

### The data model

```mermaid
erDiagram
    contacts ||--o{ contact_tags : "@ElementCollection"
    contacts ||--o{ interactions : "@OneToMany / @ManyToOne"
    contacts {
        bigint id PK
        varchar first_name "NOT NULL"
        varchar last_name
        varchar email "UNIQUE, optional"
        varchar phone
        varchar organization
        varchar notes
    }
    contact_tags {
        bigint contact_id FK
        varchar tag
    }
    interactions {
        bigint id PK
        bigint contact_id FK
        varchar type "CALL, MESSAGE, MEETING, OTHER"
        date happened_on
        varchar note
    }
```

Hibernate creates the tables itself (`hbm2ddl.auto=update`). "Last contact" in the list is a `@Formula` — a
subquery `max(happened_on)` that the database calculates on every read.

| Layer | Classes | What it shows |
|---|---|---|
| Spring without Boot | `AppInitializer` (instead of `web.xml`), `HibernateConfig`, `WebConfig` | how Spring MVC is wired by hand: DispatcherServlet, root and servlet contexts, `@EnableWebMvc`, Swagger (springdoc) configured manually |
| Data | `Contact`, `Interaction` (`@Entity`), `ContactDao` / `InteractionDao` | Hibernate `SessionFactory`, HQL with parameters, `@ElementCollection`, `@OneToMany` with cascade, `@Formula`, dirty checking on update |
| Logic | `ContactService` / `ContactServiceImpl`, `CsvExporter` | validation and clean-up of the input, 404 / 409, the journal; CSV by RFC 4180 with protection against formula injection |
| Web | `ContactController`, `RestExceptionHandler`, `ContactRequest` / `InteractionRequest` (`dto`) | REST (GET / POST / PUT / DELETE), `ResponseEntity`, `@RestControllerAdvice`; request bodies are separate classes, not the entities (no mass assignment) |
| Tests | `ContactApiTest`, `ContactUiTest` + `pages/*`, `WireMockLearningTest`, `ContactServiceImplTest`, `ContactControllerTest`, `DaoH2Test`, `CsvExporterTest` | black-box API and UI tests, Page Object + widgets, mocks, unit tests without Spring, the DAOs on real Hibernate with an in-memory H2 |

### The API

| Request | Answer |
|---|---|
| `GET /contacts` | `200` and the list, sorted by name |
| `GET /contacts?q=ivan&tag=family` | the same, filtered: `q` — any part of a name, email, phone, organization or notes; `tag` — one tag |
| `GET /contacts/{id}` | `200` and the contact, or `404` |
| `POST /contacts` with `{"firstName", "lastName", "email", "phone", "organization", "notes", "tags": [...]}` | `201 Created`, `Location: /contacts/{id}` and the saved contact |
| `PUT /contacts/{id}` with the same body | `200` and the contact; every field is replaced, the journal stays |
| `DELETE /contacts/{id}` | `204`; the tags and the journal go with it |
| `GET /contacts/tags` | the tags in use, sorted |
| `GET /contacts/export.csv` | every contact as a CSV file (UTF-8 with BOM for Excel) |
| `GET /contacts/{id}/interactions` | the journal, newest first |
| `POST /contacts/{id}/interactions` with `{"type": "CALL", "happenedOn": "2026-12-06", "note": "..."}` | `201`; the date defaults to today |
| `DELETE /contacts/{id}/interactions/{entryId}` | `204` |
| — no first name, a wrong email or phone, a too long field, no type, a broken JSON, a non-numeric id | `400` |
| — an email that another contact already has (any letter case) | `409` |

Errors come as JSON: `{"status": 400, "error": "Bad Request", "message": "firstName is required"}`.
Text is trimmed, an empty string becomes "not set", the email and the tags are lowercased.
Swagger UI: `/swagger-ui.html`, the OpenAPI document: `/v3/api-docs`.

## Tests

| Module | Test | Kind | Count |
|---|---|---|---|
| `backend-app` | `ContactServiceImplTest` | unit, JUnit 5, in-memory DAOs instead of Hibernate | 28 |
| `backend-app` | `ContactControllerTest` | unit, the controller and the error handler called directly (status codes, `Location`, CSV headers) | 9 |
| `backend-app` | `DaoH2Test` | the DAOs on real Hibernate with an in-memory H2 (PostgreSQL mode): search, tags, journal, `@Formula`, cascade | 5 |
| `backend-app` | `CsvExporterTest` | unit, the CSV format and formula injection | 4 |
| `backend-app` | `ContactTest` | unit, the entities | 3 |
| `aqa-framework` | `ContactApiTest` | API on the running app: CRUD, search, tags, journal, CSV, 400 / 404 / 409 | 17 |
| `aqa-framework` | `ContactUiTest` | UI in Chrome: create, search, edit, delete, journal, an error in the form, menu, XSS | 9 |
| `aqa-framework` | `WireMockLearningTest` | a mocked external service | 1 |

`./run.sh test` runs them against a **separate copy** of the stack (compose project `personal-crm-test`, ports
8084 / 5441, a fresh database that is removed afterwards) — the tests never write into your real contacts.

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

## How to run

**You need:** JDK 8 or newer and Docker; Chrome for the UI tests. Maven is not needed: `./mvnw` downloads it.

```bash
./run.sh            # Git Bash on Windows, Linux, macOS
```

```powershell
.\run.ps1           # Windows PowerShell 5.1 or PowerShell 7
```

`./run.sh` builds the WAR, starts PostgreSQL and Tomcat in Docker and prints how many contacts are in the database.
Open <http://localhost:8080/>. The app and the database answer **only on this computer** (`127.0.0.1`): there is
no login, so they are not opened to the local network.

| Command | What it does |
|---|---|
| `./run.sh` | build + start the CRM |
| `./run.sh demo` | the same + three example requests (201, 400, 404); adds a contact "Demo Contact" |
| `./run.sh stop` | stop the containers — **the contacts stay** |
| `./run.sh backup` | dump the database to `backups/crm-<date>.sql` (git ignores the folder) |
| `./run.sh restore backups/crm-<date>.sql` | load such a dump back (replaces the current data) |
| `./run.sh reset` | delete the database volume — **all the contacts** (asks for `yes`; `./run.sh reset --yes` without asking) |
| `./run.sh test` | backend unit tests, then all `aqa-framework` tests on a separate test copy |
| `./run.sh api` / `./run.sh ui` | only the API tests / only the UI tests (headless), also on the test copy |
| `./run.sh unit` | only the backend unit tests, no Docker |
| `./run.sh help` | this list |

The same modes in PowerShell: `.\run.ps1 backup`, `.\run.ps1 restore backups\crm-<date>.sql` and so on.

Ports 8080 or 5440 busy: `APP_PORT=8090 DB_PORT=5433 ./run.sh`
(PowerShell: `$env:APP_PORT = "8090"; $env:DB_PORT = "5433"; .\run.ps1`). The test copy: `TEST_APP_PORT`,
`TEST_DB_PORT`. The database for DBeaver: `localhost:5440`, database `crm`, `postgres` / `postgres`.

### Keeping the data safe

- The contacts live in the Docker volume `personal-crm_crm-data`. `stop`, a restart of Docker or the computer and a
  rebuild of the image keep it; `./run.sh reset` and `docker compose down -v` delete it.
- Two kinds of backup: **CSV** from the page (the "⬇ CSV" button) — readable, for Excel; **`./run.sh backup`** — a
  full SQL dump with the journal, for `./run.sh restore`.

### In an IDE

Run `backend-app` on a local Tomcat 9 with the application context `/` (the IDE way of the first stages): set
`JDBC_URL`, `JDBC_USER`, `JDBC_PASSWORD` for your PostgreSQL (without them: `localhost:5432/postgres`,
`postgres`/`postgres`). The tests take the address from `-Dbase.url=...` (default `http://localhost:8080`).

### Without the scripts

```bash
./mvnw package -pl backend-app -am -DskipTests      # backend-app/target/employee-app.war
docker compose up -d --build --wait                 # Tomcat :8080, PostgreSQL :5440
./mvnw test -pl aqa-framework -Dselenide.headless=true   # writes test contacts into this database!
docker compose down                                 # -v also deletes the data
```

## Roadmap

The project followed a written plan (three long design chats). Its history:

| Stage | Status |
|---|---|
| 1. Backend core: Spring (no Boot) + Hibernate + PostgreSQL, REST | ✅ |
| 2. API testing framework: TestNG + REST Assured | ✅ |
| 3. Frontend (legacy MVP): HTML + JS + Bootstrap, modal window | ✅ |
| 4. UI automation and documentation: Selenide, Page Object, Page Elements, Swagger | ✅ |
| 5. Containerization: Dockerfile, Docker Compose | ✅ (Testcontainers did not work with Java 8 on Windows; the attempt is kept in the branch `application-variant-N1`) |
| 6. CI/CD: Checkstyle + Allure, GitHub Actions, Allure on Pages, SonarCloud, Docker Hub, OWASP ZAP | ✅ |
| 2026 clean-up: validation and error codes, XSS, the pipeline tests the built image | ✅ |
| **Final: Employee Manager → Personal CRM** (contacts, tags, journal, search, CSV, persistent data) | ✅ December 2026 |

**Moved to a new project** (it starts on a current stack instead of carrying Java 8 and a WAR in Tomcat):

| From the plan | |
|---|---|
| 7. Modernization | Spring Boot, Flyway / Liquibase, DTOs instead of entities in the API |
| 8. Modern frontend & mobile | React or another component framework, PWA, mobile emulation in the UI tests |
| 9. Cloud & orchestration | Kubernetes manifests, a local cluster |
| Extra mile | microservices behind an API gateway with contract tests (Pact), secrets in HashiCorp Vault, a Jenkins pipeline, Testcontainers |
| Mobile | an Android app + Appium tests in the test framework, an emulator in CI |

## Final version: Employee Manager → Personal CRM (December 2026)

**What changed**
- `Employee` (name, email, department, salary) became `Contact` (name, phone, email, organization, notes, tags) and
  got a second entity `Interaction` — the journal. Every `Employee*` class became a `Contact*` class; most of them
  changed by more than half, so Git shows them as new files — the Employee versions stay in the history under their
  old names (e.g. `backend-app/src/main/java/model/Employee.java` before this commit).
- The API grew from "create and read" to full CRUD: `PUT` and `DELETE`, search and a tag filter, the list of tags,
  the journal, a CSV export; `/employees` became `/contacts`. Only the first name is required now; the email stays
  unique, but is optional, and its letter case no longer makes a "new" address.
- The page: search, a tag filter, edit and delete in the table, the card of a contact with the journal, errors of
  the server shown in the form instead of `alert()`.
- **The data survives.** The database got a named volume (before, every `docker compose down` lost it),
  `./run.sh stop` no longer deletes it; new `reset`, `backup` and `restore` modes.
- **The tests no longer touch the real data**: `./run.sh test` / `api` / `ui` run on their own compose project with
  a fresh database.
- The app and the database answer only on `127.0.0.1` (personal data and no login).
- **The flaky form test came back** (1 run of ~5): waiting for the end of the fade-in was not enough — Bootstrap
  moves the focus into the window a moment later and that could still eat the first typed characters. The page
  now puts the cursor into the first field on Bootstrap's `shown` event and marks the window `data-ready`; the page
  objects wait for that mark.
- Tests: unit 14 → 49, API 8 → 17, UI 4 → 9 (search, edit, delete, journal, an error in the form, XSS in the tags
  and the organization too).

**The same as before:** the layers `Controller → Service → DAO → Entity`, the hand-made Spring configuration, the
error handling, the CI pipeline (Checkstyle, Sonar, ZAP, Allure, Docker Hub), the Page Object / widget framework,
the Codespaces setup. The repository keeps its name, so the links, the Sonar project and the Docker Hub image stay.

## 2026 clean-up

(Before the final version, on the Employee Manager code.)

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
  expected 400 after the fix, and six more negative tests were added.
- The UI test "the new employee is the last row" depended on the order PostgreSQL returned the rows in:
  `order by id`.
- **A flaky UI test.** The create test failed in about 1 of 8 runs: it typed into the form while the Bootstrap
  modal was still fading in, the first field was sometimes lost, the page refused a form without a name and the
  window stayed open. The modal page object waits for the end of the animation (16 runs out of 16 green).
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
- Unit tests of the business rules, more API tests and the XSS UI test.
- `.idea/` and an empty file `dummy` removed from git; `/* Описание (2026): ... */` above the classes.
- The commits made on a second computer were recorded under that computer's git identity; their author was set to
  mine (dates and content unchanged).

## Known issues

- Java 8 and Spring 5.3 are old and no longer get free updates; that was the point of the project (the stack of the
  vacancy). The modern stack is the job of the next project.
- No login: the CRM is for one person on their own computer (hence `127.0.0.1`). Do not publish the ports.
- The tables are created by Hibernate (`hbm2ddl.auto=update`), not by migrations; renaming a column would need a
  manual SQL step. Flyway is on the list of the next project.
- Requests come in as separate classes (`ContactRequest`, `InteractionRequest`), but the answers are the entities
  themselves (Jackson writes them; the journal is hidden with `@JsonIgnore`). Full DTOs both ways are a job for the
  next project.
- springdoc stays on 1.6.15, the version the manual Swagger setup without Spring Boot (`WebConfig`) was made for.
- The tests share one database within a run; unique names come from timestamps.
- SonarCloud coverage counts only the unit tests (the code that runs inside Docker during the E2E tests is not
  measured); the DAOs are covered by `DaoH2Test` on H2, not on PostgreSQL.
- The old `employees` table is not migrated: the Employee data was demo data.

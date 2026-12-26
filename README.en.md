<div align="center">

# Turno API

**The server behind [Turno](https://github.com/betobelch/turno): schedules, rest rules, swaps and auditing, with authorization on every endpoint.**

![Java](https://img.shields.io/badge/Java_25-437291?style=flat-square&logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring_Boot_4-6DB33F?style=flat-square&logo=springboot&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL_18-4169E1?style=flat-square&logo=postgresql&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-2496ED?style=flat-square&logo=docker&logoColor=white)
[![CI](https://github.com/betobelch/turno-api/actions/workflows/ci.yml/badge.svg)](https://github.com/betobelch/turno-api/actions/workflows/ci.yml)
[![MIT license](https://img.shields.io/badge/license-MIT-blue?style=flat-square)](LICENSE)

[🇧🇷 Português](README.md) · 🇺🇸 English

</div>

> [!IMPORTANT]
> The rule values are examples and **not legal advice**. Before any real use, check each one with HR and legal counsel against the applicable law and collective agreements.

## The problem

Turno started with an API simulated inside the browser. That works for a demo, not for operations: each browser has its own data, there are no real passwords, and two people never edit the same week. A real schedule needs one place that decides who can do what, which rule applies, and what happens when two managers touch the same Monday.

## The solution

- **Three roles, checked on the server.** Administrators see everything, managers only their own departments, and employees only the published schedule of their department and their own swaps.
- **Rules engine in plain Java**, with the same test cases as the TypeScript engine. Each site sets the value of each rule and whether it blocks or warns.
- **A conflict between managers becomes a 409 with an explanation:** who changed the week, and when. Nothing is silently overwritten.
- **Swaps** with defined states. Approval checks both people's rules and changes the schedule in the same transaction.
- **Weekly coverage, day panel and hours report** in JSON and CSV, in the operation's time zone.
- **Audit log** of who did what, with the values before and after.

## Technologies

- **Java 25** and **Spring Boot 4**: Web, Data JPA, Security with JWT, Validation and Actuator.
- **PostgreSQL 18** and **Flyway**. Hibernate only validates the schema.
- **springdoc** for Swagger.
- **JUnit**, **AssertJ**, **Testcontainers** and **ArchUnit**. **JaCoCo**, **Spotless** and **Checkstyle** in the build.
- **Docker** and **GitHub Actions**.

### Architecture

```mermaid
flowchart LR
  A[Angular] -->|JWT| S[Security]
  S --> C[Controllers and DTOs]
  C --> V[Services: transaction and scope]
  V --> D[Domain: rules, swaps, coverage]
  V --> R[Repositories]
  V --> H[Audit]
  R --> P[(PostgreSQL)]
  H --> P
```

Packages follow the domain: `auth`, `cadastros` (records), `escala` (schedule), `regras` (rules), `trocas` (swaps), `painel` (panel and reports) and `auditoria` (audit). ArchUnit makes sure the `dominio` packages know nothing about Spring, Jakarta, Hibernate or Jackson, and that no controller uses entities.

### Technical decisions

- **Short JWT and single-use refresh.** The access token lasts 15 minutes and is not looked up in the database. The refresh token lasts 7 days, is replaced on every use, and only its hash is stored. If a used one comes back, the whole session ends.
- **Optimistic concurrency per week and department.** Whoever saves states the version they were looking at. `@Version` alone would not be enough: it protects the transaction, not the minutes a screen stayed open. The same save sent again after a lost response is accepted without duplicating.
- **The server is the source of truth.** The front end computes the rules for an instant answer, and the server checks everything again. In a draft, a block is saved and becomes an issue; in a published week, the save is refused.
- **Only what a change makes worse is reported.** A schedule that already has problems can be fixed step by step.
- **Instants in UTC, rules in the operation's time zone.** A shift is a wall-clock date and time. Rest is computed in real time, so a night when the clocks change has one hour more or less.
- **"Crosses midnight" is not a field.** A shift that ends at or before its start time ends the next day. Storing both would let them contradict each other.
- **Domain in Portuguese, contract in English.** The contract already existed in the front end. Enums do the translation.
- **The reason for an absence is refused.** An unavailability has a start and an end. Any unknown field returns 400.

### Contract

The contract is in [docs/openapi.yaml](docs/openapi.yaml), identical to the front end's. A test compares routes, parameters, fields and values with what the code publishes. Replacing the simulator with a server required version 2.0.0:

| What changed | Why |
| --- | --- |
| `POST /auth/login` takes email and password and also returns a refresh token. New `/auth/refresh` and `/auth/logout` | Real sessions |
| `sectorIds` on the user | A manager can have more than one department |
| `version` on weeks; `weeks` in `/schedule/changes`, `/publish` and `/close`, which now return the saved weeks | Optimistic concurrency |
| New `/schedule/validate`, `/schedule/issues` and `/schedule/coverage` | Rules on the server |
| New `/today`, `/reports/hours` and `/reports/hours.csv` | Panel and report |
| Lists with filters, sorting and pages for every record type | Volume |
| ProblemDetail errors with `code`, invalid fields and violations | One format |
| `before` and `after` in the audit log | Traceability |

Demo accounts and the data reset exist only in the simulator, marked with `x-so-no`.

## Results

- **127 tests**: 59 unit and architecture tests and 68 integration tests on a real PostgreSQL.
- **Coverage:** 100% of lines and 96% of branches in the domain packages; 96% of lines overall. The build fails below 80% in the domain.
- **Turno in Angular works with it** by changing only the environment configuration. Five browser tests cover sign-in, token renewal, validation while dragging and a conflict between two users.
- **The browser tests found a bug the API tests could not see:** CORS was configured, but Spring Security was not using it. There is a test for it now.
- **The contract test found another:** the API announced shift overlap as a configurable rule, and it always blocks.

## Running

### With Docker

```bash
docker compose up --build
```

Starts the API and PostgreSQL with the demo company.

- API: `http://localhost:8080/api`
- Swagger: `http://localhost:8080/swagger-ui`
- Health: `http://localhost:8080/actuator/health`

Weeks are created around the day of the first load. To rebuild them, `docker compose down -v`.

### Demo users

Every password is `turno-demo`. It only exists in the `demo` profile.

| Role | Email | Scope |
| --- | --- | --- |
| Administrator | `admin@turno.example` | Everything |
| Manager | `gestora.norte@turno.example` | Operations at the North garage |
| Manager | `gestora.sul@turno.example` | Operations and maintenance at the South garage |
| Employee | `caio.nogueira@turno.example` | Own schedule. The 40 employees follow `first.last` |

### With the front end

In the [Turno](https://github.com/betobelch/turno) repository:

```bash
npm install
npm run start:api   # http://localhost:4200, using http://localhost:8080/api
```

The command uses `src/environments/environment.api.ts`, with `useMockApi: false` and the `apiUrl`. `npm start` keeps the simulated API.

### Ready-made requests

[docs/turno-api.http](docs/turno-api.http) opens in VS Code with the REST Client extension and walks through sign-in, schedule, swaps and reports.

### Development

Requires JDK 25. Maven comes with the project.

```bash
./mvnw verify            # formatting, style, tests and coverage
./mvnw spotless:apply    # formats the code
```

Integration tests start a PostgreSQL with Testcontainers. Without Docker, point `TESTES_DB_URL` to a **disposable** database with user and password `turno`: the tests erase its data.

### Configuration

| Variable | Use |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | `dev` (default), `demo` or `prod` |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | PostgreSQL connection |
| `JWT_SECRET` | Signing secret, 32 characters or more. No default outside the `demo` profile, which draws one at each start |
| `JWT_DURACAO`, `JWT_RENOVACAO` | Token lifetimes: `15m` and `7d` |
| `CORS_ORIGINS` | Front-end addresses, separated by commas |
| `TURNO_FUSO` | `America/Sao_Paulo` |
| `SWAGGER_ENABLED` | Turns Swagger on in the `prod` profile |

## Limitations

- **No user management or password recovery.** Accounts come from the demo load.
- **No limit on sign-in attempts.** In production it must exist at the edge or here.
- Changing someone's role or departments only takes effect when the access token expires, within 15 minutes.
- Optimistic concurrency covers the schedule. For records, the last save wins.
- Changing the times of a shift template also changes past weeks that use it.
- Night hours are clock hours, without Brazil's reduced night hour and without subtracting the break.
- Duplicating a browser tab copies the refresh token. When both tabs use it, the session ends.
- Error messages are in Portuguese; `code` is stable and language-neutral.

**Next versions:** user management, attempt limits, notifications and automatic scheduling.

## License

[MIT](LICENSE). The company, people and schedules are fictional.

---

Made by **Roberto Belchior** · [Bit & Traço](https://any.bittracos.workers.dev)

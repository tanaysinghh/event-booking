# Decisions

Each entry gives the options considered, the choice made and the reason. Facts about versions and platforms were checked against official documentation on 12 December 2026 (sources at the end). Anything not verified is marked **unverified**.

---

## D-01 Backend language: Java, not Node, Python or Ruby

- **Brief:** lists Node.js/TypeScript, Python or Ruby for the backend.
- **Exception:** Incubyte gave the candidate freedom to use any stack for this assessment.
- **Choice:** Java 21 with Spring Boot.
- **Reason:** Java is one of the candidate's strongest languages, so every line can be explained and defended in the interview. Spring gives mature, well-documented building blocks for exactly what this brief stresses: security, transactions and validation. Everything else in the brief still applies.

## D-02 Framework and test library versions

- **Options:** Spring Boot 3.5.x (JUnit 5; its open-source support line has ended, 3.5.16 being its final OSS release), 4.1.x, or 4.2.x (current stable).
- **Choice:** Spring Boot **4.2.x** (4.2.0 at the time of writing), Java 21 (Temurin 21.0.5 is installed). Pin the exact patch version at scaffold time.
- **Consequence:** Boot 4.2 manages **JUnit Jupiter 6.1.3**, not JUnit 5. The project brief asked for "JUnit 5". JUnit 6 keeps the same Jupiter programming model (`@Test`, assertions, extensions), so the tests read the same. Staying on JUnit 5 would mean an unsupported Boot 3.5 line, which is a worse trade.
- **Other managed versions** (Boot 4.2.0): Spring Security 7.2.0, Flyway 12.11.0, PostgreSQL JDBC 42.7.14, Testcontainers 2.0.5, AssertJ 3.27.7, Mockito 5.24.0, Jackson 3 (`tools.jackson`) 3.1.8.

## D-03 Build tool: Maven, through its wrapper

- **Options:** Maven or Gradle. Neither is installed globally, so a wrapper is required either way.
- **Choice:** Maven with the Maven Wrapper (`mvnw`, `mvnw.cmd`, `.mvn/wrapper`). It comes from Spring Initializr when the backend is scaffolded in Phase 2. No global install is needed by the candidate or a reviewer.
- **Reason:** Initializr's default and the more widely read build file. JaCoCo and the Surefire HTML report plugin are standard Maven plugins. Gradle's speed advantage does not matter for a project this size.
- **Windows note:** `.gitattributes` forces LF for `mvnw`, so it runs on Linux and macOS even though Git on this machine converts to CRLF (`core.autocrlf=true`, seen in the commit rehearsal).

## D-04 Project folder inside OneDrive

The project lives in `C:\Users\tanay\OneDrive\Desktop\...` and must not move.

- **Risks:**
  - OneDrive tries to upload `node_modules` (tens of thousands of files) and `target/`, which wastes CPU and bandwidth.
  - Its file locks cause `EPERM`/`EBUSY` errors during `npm install`, Vite builds and Maven `clean`.
  - Syncing `.git` while Git writes to it can create conflict copies (e.g. `index-PCNAME`), which can corrupt the repository.
  - "Files On-Demand" can turn files into cloud-only placeholders.
- **Mitigation (simplest first):**
  1. **Pause OneDrive syncing** for the working sessions: tray icon → Pause syncing → 24 hours. Resume only when no build or Git operation is running.
  2. Right-click the project folder → **Always keep on this device**, so no file becomes a placeholder.
  3. If `EPERM` errors still happen, close editors and file watchers on the folder and retry. As a last resort, move `node_modules` outside OneDrive with a directory junction (`mklink /J`). **Unverified:** that OneDrive skips junction targets. Test before relying on it.
- **Backup:** GitHub is the real backup, not OneDrive. Do not use OneDrive's "Choose folders" to exclude the folder: that deletes the local copy.

## D-05 Authentication

- **Options for issuing and checking tokens:**
  - (a) Spring Security's OAuth2 Resource Server, with `NimbusJwtEncoder`/`NimbusJwtDecoder` and an HMAC key.
  - (b) The `jjwt` library plus a hand-written filter.
  - (c) Server sessions with cookies.
- **Choice:** (a). One symmetric key signs **HS256** JWTs.
  - Issue: `NimbusJwtEncoder.withSecretKey(key)` (builder added in Spring Security 7.0; its default algorithm is HS256).
  - Verify: `NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256)`. This must be a `JwtDecoder` bean: Boot's `spring.security.oauth2.resourceserver.jwt.*` properties have no secret-key option, and the decoder trusts only RS256 by default. Verified against the Spring Security 7.2.0 jar in Phase 2. The decoder's `JwtTimestampValidator` is given the application `Clock`, so expiry is judged by the clock that issued the token.
- **Reason:** the brief asks for token-based authentication. Spring's own JWT support needs no extra library and no hand-written filter, which leaves less security code to get wrong. Cookie sessions would not be "token-based" and would also need CSRF protection.
- **Token contents:** `sub` = user id, `role` = `USER` or `ADMIN`, `iat`, `exp`. A `JwtAuthenticationConverter` maps the `role` claim to the authority `ROLE_<role>`.
- **Lifetime:** **60 minutes**, no refresh token. That is long enough for a review session, and a stolen token is only useful for a short time. Refresh tokens are out of scope.
- **Secret:** read from the `JWT_SECRET` environment variable, at least 32 bytes. The app refuses to start without it.
- **Password hashing:**
  - Options: BCrypt (in Spring Security, no extra dependency), Argon2 (needs BouncyCastle), PBKDF2.
  - Choice: **BCrypt**, through Spring's `BCryptPasswordEncoder` at its default cost (10).
  - BCrypt only reads the first 72 bytes of a password, so passwords are limited to 8–72 characters and at most 72 bytes in UTF-8.
- **Where the client keeps the token:**
  - Options:
    - Memory only: safest against XSS, but lost on reload.
    - `sessionStorage`: one tab only.
    - `localStorage`: survives reloads and tabs.
    - `httpOnly` cookie: not readable by scripts, but needs CSRF protection and cross-site cookie settings when the API is on another domain.
  - Choice: **`localStorage`**, with the 60-minute expiry.
  - The trade-off: any XSS could read the token. Mitigations:
    - React escapes output, and `dangerouslySetInnerHTML` is never used.
    - The token is short-lived.
    - The client drops the token on any 401.
  - The UX benefit (staying logged in across reloads and new tabs) was worth that for a demo.
- **Admin creation:**
  - Options: a registration flag (rejected: it lets anyone choose their role), a seeded SQL migration (rejected: it puts a known password hash in the repo), or a startup bootstrap from environment variables.
  - Choice: on startup, if `ADMIN_EMAIL` and `ADMIN_PASSWORD` are set and no user has that email, create an `ADMIN` user.
  - No endpoint ever creates or promotes an admin.
  - **Registration always creates `USER`.** The request DTO has no role field, and a test sends `"role":"ADMIN"` and asserts `USER`.

## D-06 Preventing overselling, and double cancellation

| Option | How it works | Verdict |
|---|---|---|
| **Conditional atomic UPDATE** | `UPDATE events SET seats_available = seats_available - :n WHERE id = :id AND seats_available >= :n AND starts_at > :now`. 1 row = success, 0 rows = reject. | **Chosen** |
| Pessimistic lock | `SELECT … FOR UPDATE`, check in Java, then UPDATE | Correct, but two round trips, and the row lock is held while Java runs |
| Optimistic `@Version` | Read version, update `WHERE version = :v`, retry on conflict | Under contention for the last seats most requests fail and need retry loops |
| SERIALIZABLE isolation | Database detects conflicting transactions | Correct, but every caller must retry on SQLSTATE 40001, and it is harder to reason about |

- **Why the atomic UPDATE:**
  - The check and the change happen in one statement. PostgreSQL takes the row lock, and under the default READ COMMITTED a waiting UPDATE re-checks its `WHERE` clause against the newly committed row. So two requests for the last seat cannot both succeed, and there are no retries.
  - A `CHECK (seats_available >= 0)` constraint is a second line of defence.
- **Atomicity with the booking record:** the seat UPDATE and the `INSERT INTO bookings` run in one `@Transactional` service method. If the insert fails, the seat change rolls back. When the UPDATE affects 0 rows, the service re-reads the event to pick the precise error: `EVENT_NOT_FOUND`, `EVENT_ALREADY_STARTED` or `INSUFFICIENT_SEATS`. That read only chooses the message; the decision was already made atomically.
- **Two simultaneous cancellations of one booking:**
  - The cancel runs `UPDATE bookings SET status = 'CANCELLED', cancelled_at = :now WHERE id = :id AND user_id = :uid AND status = 'CONFIRMED'`.
  - Only if exactly 1 row changes does it run `UPDATE events SET seats_available = seats_available + :tickets WHERE id = :eventId`, in the same transaction.
  - The second concurrent cancel waits for the row lock, re-checks `status = 'CONFIRMED'`, finds it false and changes 0 rows. It then returns `BOOKING_ALREADY_CANCELLED`, so seats are returned exactly once.
- **Overwriting seats from other writes:** the update endpoint (`PUT`) cannot change seats (see D-12), and its SQL never writes `seats_available`. So an admin edit cannot overwrite a concurrent booking's decrement. `add-seats` uses `seats_available = seats_available + :n`.
- **Deleting an event while someone books it:** the delete first locks the event row (`SELECT … FOR UPDATE`) and only then counts confirmed bookings. Bookings lock the same row through their UPDATE, so the two are serialised. The booking UPDATE also requires `deleted_at IS NULL`. A booking that waited behind a delete therefore re-checks, finds the event deleted, and gets 404.
- **How the code gets there (honest TDD, D-15):** the first booking implementation is a naive read-then-write. The concurrency test is written against it and must be seen to fail (oversold seats) before the conditional UPDATE replaces it. Cancellation follows the same path.

## D-07 Data access and migrations

- **Data access options:**
  - (a) JPA/Hibernate
  - (b) Spring Data JDBC
  - (c) Spring's `JdbcClient` with hand-written SQL
- **Choice:** (c) **`JdbcClient`** behind small repository classes, one per table.
- **Reason:**
  - The concurrency design depends on exact SQL: conditional UPDATEs and row counts. JPA's dirty checking writes back every mapped column by default, which could silently write a stale `seats_available`. Its persistence context also goes stale after bulk updates.
  - With three tables, plain SQL is short, visible in code review, and easy to defend.
  - Spring Data JDBC also saves whole aggregates, which has the same stale-write risk.
- **Migrations options:** Flyway (plain versioned SQL) or Liquibase (XML/YAML/SQL changelogs with rollback metadata).
- **Choice:** **Flyway**, with plain SQL files `V1__users.sql`, `V2__events.sql`, `V3__bookings.sql`, added slice by slice.
  - The SQL-first style matches `JdbcClient`, and the constraints that back the business rules sit in plain SQL.
  - Boot 4 needs `spring-boot-starter-flyway` **plus** `org.flywaydb:flyway-database-postgresql`.
- **IDs:** `BIGINT GENERATED ALWAYS AS IDENTITY`. These are simpler than UUIDs and readable in tests. Guessable ids are harmless because every booking action checks ownership.

## D-08 Time

- **Storage:** `TIMESTAMPTZ` columns, which PostgreSQL stores as UTC. Java uses `Instant` everywhere in the domain.
- **API input:** ISO-8601 **with an offset**, e.g. `2026-12-20T19:30:00+05:30` or `…Z`. A timestamp without an offset is rejected (400), because it is ambiguous.
- **API output:** always UTC, e.g. `2026-12-20T14:00:00Z`. The browser shows it in the user's local time zone.
- **Which clock decides "already started":** the **API server's** `java.time.Clock`, injected as a Spring bean (`Clock.systemUTC()` in production).
  - The service passes `now` into SQL as a parameter, rather than calling `now()` in the database, so a single, testable clock decides.
  - An event has started when `starts_at <= now`. "Upcoming" means `starts_at > now`.
  - The frontend disables the Book and Cancel buttons using the browser's clock, for UX only; the server decides.
- **Tests:** they swap in a fixed or mutable `Clock` bean, so "event has started" is tested by moving the clock, not by waiting.
- **Precision:** the production clock is `Clock.tick(Clock.systemUTC(), 1 µs)`. PostgreSQL stores microseconds, and a finer clock made a booking's `bookedAt` in the POST response differ from the stored value (found in the Phase 2 review).

## D-09 Money

- **Options:** `double` (rejected: binary floating point, so 0.1 + 0.2 ≠ 0.3), integer minor units (`long` paise), or `BigDecimal` with `NUMERIC`.
- **Choice:** **`BigDecimal`** in Java and **`NUMERIC(10,2)`** in PostgreSQL. Booking totals use `NUMERIC(19,2)`. The Phase 1 plan used `NUMERIC(12,2)`, which overflows at the largest valid booking: 1,000,000 × 1,000,000 = 10¹², which needs 13 integer digits (corrected in D-15).
  - The total is `unitPrice.multiply(BigDecimal.valueOf(tickets))`, which is exact.
  - JSON carries amounts as numbers with two decimals, e.g. `1499.50`. Jackson reads JSON numbers straight into `BigDecimal` without going through `double`.
  - Input with more than 2 decimal places is rejected.
- **Currency:** a single currency, **INR**, fixed in configuration and shown by the UI (`₹1,499.50`). It is not stored per event: multi-currency is not in the brief.
- **Price snapshot:** each booking stores `unit_price`, copied from the event at booking time. Later price edits do not change existing bookings.

## D-10 Error format

- **Options:** a custom `{error, message}` object, or RFC 9457 Problem Details (`application/problem+json`, built into Spring as `ProblemDetail`).
- **Choice:** **Problem Details** with two extension members: a stable machine-readable `code`, and `errors` (a list of field errors, for validation failures only).
  ```json
  {
    "type": "about:blank",
    "title": "Conflict",
    "status": 409,
    "detail": "Only 3 seats are available for this event.",
    "instance": "/api/events/7/book",
    "code": "INSUFFICIENT_SEATS"
  }
  ```
- **Coverage:** the same shape for every error, including 401 and 403 from Spring Security (custom `AuthenticationEntryPoint` and `AccessDeniedHandler`), 405 and 415 from Spring MVC, and unexpected 500s (no stack trace or SQL in the body).
- **Codes and statuses:** listed in SPEC.md §5. A `code` never changes once published; `detail` text may.

## D-11 Test strategy

| Level | Tooling | What it covers |
|---|---|---|
| Unit | JUnit Jupiter 6, AssertJ, Mockito | Service rules with repository fakes or mocks (validation, error selection, price maths, clock decisions), JWT issuing and parsing |
| Web slice | `@WebMvcTest` + Spring Security test | Request mapping, validation → 400 shape, 401/403, status codes and the JSON error shape |
| Integration, real PostgreSQL | `@SpringBootTest` + **Testcontainers** (`org.testcontainers.postgresql.PostgreSQLContainer` with `@ServiceConnection`), Flyway migrations applied | Repositories' SQL, database constraints, the full HTTP flows, and **concurrency** |
| Concurrency | Integration test using `ExecutorService` + `CountDownLatch` | 20 threads each book 1 ticket for an event with 5 seats: exactly 5 bookings, 15 `INSUFFICIENT_SEATS`, seats = 0. Two threads cancel the same booking: one success, one `BOOKING_ALREADY_CANCELLED`, seats returned once. |
| Frontend unit and component | Vitest + React Testing Library (+ `@vitest/coverage-v8`) | Forms, Book button disabled rules (sold out or started), Cancel visibility, API client 401 handling |
| End to end (cuttable) | Playwright | Register → login → admin creates event → user books → cancels |

- **Why Testcontainers rather than a Neon test branch:**
  - The Docker daemon was confirmed working (Docker Desktop 29.8.2, WSL2).
  - Testcontainers gives every run a clean, local, free PostgreSQL. It needs no network or secrets, and a reviewer can run it with Docker alone.
  - A Neon test branch stays a documented fallback only if Docker becomes unavailable. It would be pointed to via `SPRING_DATASOURCE_*` variables.
- **Why not H2:** the brief rejects in-memory databases. The concurrency behaviour also depends on PostgreSQL's locking.
- **Test runners:** unit tests are `*Test` and run in Maven's `test` phase (Surefire). Integration tests are `*IT` and run in `integration-test`/`verify` (**Failsafe**). Surefire ignores `*IT` by default, so without Failsafe those tests would silently never run (corrected in D-15).
- **Reports:**
  - `./mvnw verify` produces one HTML test report built from both `surefire-reports` and `failsafe-reports` (`maven-surefire-report-plugin`).
  - It also produces one **JaCoCo** coverage report (`target/site/jacoco/index.html`) from a single execution file that both runners append to.
  - The frontend runs `vitest run --coverage`.
  - A snapshot of these reports goes into `docs/test-report/` for the README, because the brief asks for "a test report showing the results".
- **Coverage target:** at least 85% line coverage for the backend. A JaCoCo `check` fails the build below 80%.

## D-12 Gaps the brief leaves open

- **Deleting an event that has bookings:**
  - Options: cascade-delete everything, soft-delete, or refuse.
  - Choice: **refuse with 409 `EVENT_HAS_BOOKINGS`** while any CONFIRMED booking exists. If there are none, **soft-delete** it (set `deleted_at`). Revised in D-15; Phase 1 had a hard delete with cascade.
  - A deleted event behaves as 404 and is hidden from list and search. Cancelled bookings for it stay in the owner's My Bookings. Its code may be reused, because uniqueness is a partial unique index over live events only.
  - Reason: silently destroying paid bookings is worse than asking the admin to wait, and a cascade would also erase the users' booking history. A "cancel event and refund" flow is out of scope.
- **Can PUT change the seat count?**
  - **No.** `PUT` updates code, name, venue, category, date/time and price. Any `seatsAvailable` field in its body is ignored.
  - Seats change only through `add-seats`, bookings and cancellations. Each of those is a relative, atomic SQL update, so no request can overwrite another's change (see D-06).
  - `add-seats` only adds (1 to 1,000,000 per call). Reducing capacity is out of scope.
  - **Seat cap:** `seats_available` stays between 0 and 1,000,000 (validation plus a `CHECK`). `add-seats` refuses with 409 `SEAT_LIMIT_EXCEEDED` when seats + added + tickets held by confirmed bookings would pass 1,000,000. Confirmed tickets are counted because a later cancellation returns them, and that must never hit the `CHECK`. The sum is taken after `SELECT … FOR UPDATE` on the event, so concurrent bookings cannot change it mid-check.
  - **PUT on a started event:** an unchanged `startsAt` is accepted, so typos can still be fixed. A changed `startsAt` must be in the future.
- **Does search include past events?**
  - **No.** List and search both return upcoming events only (`starts_at > now`), because the UI's purpose is booking.
  - A date range in the past simply returns nothing.
- **How filters combine:**
  - Every filter is optional, and they combine with **AND**.
  - `name` and `venue` are case-insensitive substring matches; `%` and `_` in the input are treated literally.
  - `category` is an exact match.
  - `from`/`to` bound `starts_at` inclusively, and `minPrice`/`maxPrice` bound `ticket_price` inclusively.
  - `from > to` or `minPrice > maxPrice` → 400.
- **Pagination:**
  - Options: none, offset (`page`/`size`), or cursor.
  - Choice: **offset**, with `page` (0-based, default 0) and `size` (default 20, max 100). The response envelope is `{items, page, size, totalItems, totalPages}`.
  - Results are sorted by `starts_at ASC, id ASC` so pages are stable.
  - `GET /api/bookings/me` is not paginated: a user's bookings are few. Newest first.
  - Pagination is on the cut list (it is not in the brief).
- **Who may view or cancel which booking:**
  - A user sees only their own bookings, through `/api/bookings/me`. There is no endpoint that lists all bookings.
  - Only the booking's owner can cancel it, not even an admin, as the brief says "only the user who made it". Others get **403 `NOT_BOOKING_OWNER`**.
  - Any authenticated user, admins included, may book.
- **Can GET /api/events be used without logging in?** No. The brief lists it under "Events (Protected)", so the SPA shows the login page first.
- **Event code format:**
  - 3–20 characters of `A–Z`, `0–9` and `-`. Input is trimmed and upper-cased, so uniqueness is case-insensitive.
  - Enforced by a `UNIQUE` constraint. A unique-violation error from the database is mapped to 409 `EVENT_CODE_TAKEN`, which also covers two admins racing for the same code.
- **Categories:** `CONCERT`, `CONFERENCE`, `SPORTS`, `THEATRE`, `OTHER`. The brief's list is "e.g.", so `OTHER` avoids forcing a wrong label.
- **Creating or moving an event into the past:** rejected (400). Such an event could never be booked.

## D-13 Deployment plan (Phase 1; what was built is in D-22)

- **Frontend:** **Vercel**, using the Vite preset (build `npm run build`, output `dist`).
  - Needs a SPA rewrite (`/(.*)` → `/index.html`) so deep links like `/bookings` work.
  - ~~The API address comes from the build-time variable `VITE_API_BASE_URL`.~~ **Corrected in Phase 4:** the client calls relative `/api` paths and there is no `VITE_API_BASE_URL`. The Vite proxy (local) or the host's rewrite (live) sends `/api` to the API, so the browser always calls its own origin (D-20, D-22).
- **API options:**

| Option | Cost | Cold start / limits | Notes |
|---|---|---|---|
| **Vercel container runtime + Services** (Dockerfile) | Hobby plan; billed on Active CPU | Scales down after 5 min without traffic (production), then a JVM start on the next request. Default 2 GB / 1 vCPU, 300 s max duration (Hobby) | **Beta**. Lets `/api/*` be rewritten to the backend service on the same origin, so no CORS. |
| Render free web service | Free, 750 instance-hours/month | Spins down after 15 min idle; spin-up ≈ 1 min; 512 MB RAM, 0.1 CPU | Mature. 512 MB is tight for a JVM (needs `-Xmx` around 300 MB). Docker on the free tier is **unverified**. |
| Koyeb free instance | Free, one per organisation | 512 MB, 0.1 vCPU; scales to zero after 1 h idle; Frankfurt or Washington only | Far from the database region. |

- **Choice:** try **Vercel Services** with a container for the API first, **timeboxed to 45 minutes**. If the beta runtime gets in the way, deploy to **Render free** instead and set CORS for the Vercel origin.
- **Database:** Neon free plan, region **`aws-ap-southeast-1` (Singapore)**.
  - Neon offers no Indian region. Singapore is the nearest to the candidate and to reviewers in India.
  - Put the API in the same region (Vercel `sin1`, or Render Singapore) to keep each query fast.
  - Neon's free compute scales to zero after 5 minutes and wakes in a few hundred ms. The JVM start dominates the cold start, not the database.
- **Database connection:**
  - A long-lived JVM with its own small HikariCP pool (max 5) uses Neon's **direct** connection with `sslmode=require`.
  - Neon recommends its PgBouncer pooler for serverless code that opens many short connections; this API is not that.
  - Neon also says to run migrations over the direct connection.
- **This phase creates no cloud resources.** Deployment is the last, cuttable task in PLAN.md.

## D-14 Process decisions made in place of human approval

The instructions say to decide instead of waiting for approval, and to record it here.

- `/spec` (Agent Skills) asks for human approval of the spec before planning. **Approved by the agent, 12 Dec 2026.** The only open question was who decides gaps (D-12), and the instructions resolve that.
- `/spec` suggests splitting into per-module specs when capabilities are independent. **Kept one `SPEC.md`**: auth, events and bookings share one small data model and are built as thin vertical slices. The instructions also ask for a single `SPEC.md`.
- `/plan` saves to `tasks/plan.md` by default. Per the instructions it is saved as **`PLAN.md`** in the repo root.
- Phases are assumed to map as: Phase 2 = backend, Phase 3 = frontend, Phase 4 = end-to-end testing, docs and deployment. PLAN.md milestones follow that order.
- Phase 1 is one commit (setup and planning only). From Phase 2 on, commits follow the test → feat → refactor rhythm, as the brief's "commit frequently" asks.

## D-15 Corrections to the plan at the start of Phase 2

The candidate's review of the Phase 1 plan found these problems. Each is fixed in SPEC.md and PLAN.md.

| Problem | Fix |
|---|---|
| `*IT` tests never run under Surefire | Add `maven-failsafe-plugin`. JaCoCo and the HTML report cover both runners. |
| `total_price NUMERIC(12,2)` overflows | `NUMERIC(19,2)`. Seats capped at 1,000,000 (validation + `CHECK`). `add-seats` past the cap → 409 `SEAT_LIMIT_EXCEEDED` (see D-12). |
| Cascade delete erases booking history | Soft delete with `deleted_at` and a partial unique index on live codes. Deleted events behave as 404 (see D-12). |
| `PUT` could not edit a started event at all | An unchanged `startsAt` is accepted; a changed one must be in the future. |
| 405 and 415 would fall through to 500 | Mapped to `METHOD_NOT_ALLOWED` and `UNSUPPORTED_MEDIA_TYPE`. |
| Two instances starting together could both insert the admin | `INSERT … ON CONFLICT (email) DO NOTHING`. |
| Port fixed at 8080, but hosting platforms set `PORT` | `server.port=${PORT:8080}`. |
| The concurrency tests could only ever be green on first run (a fake red) | T1.8 starts naive. Ticket-limit tests drive a Java check. The race test must fail against read-then-write before the conditional UPDATE is written. The same applies to cancel. |
| Service rules were only covered through HTTP | Each new service rule also gets a Mockito unit test. |

`compose.yaml` was added so a reviewer can run the app against a local PostgreSQL. Its password comes from `${POSTGRES_PASSWORD}`, so no real password is committed.

## D-17 Decisions made while building the backend (Phase 2)

- **Resolved versions:** Spring Boot 4.2.0, Spring Framework 7.1.0, Spring Security 7.2.0, Jackson 3.1.8 (`tools.jackson`), JUnit Jupiter 6.1.3, Flyway 12.11.0, PostgreSQL JDBC 42.7.14, Testcontainers 2.0.5 (image `postgres:17-alpine`), JaCoCo 0.8.16. No fallback to 4.1 was needed.
- **HTTP tests:** Boot 4 moved its HTTP test client into `spring-boot-resttestclient`. Tests use `RestTestClient` against the app on a random port, so the concurrency tests make real concurrent HTTP requests.
- **Strict integers:** Jackson's defaults turned `2.5` and `"2"` into `2`, which booked a different number than the client asked for. Whole-number fields now accept only JSON integers (`JsonConfig`). A wrong type is 400 `MALFORMED_REQUEST` naming the field.
- **Start time in the past:** checked in the service, not with `@Future`, because Bean Validation reads the system clock and the rule must use the application clock.
- **Search parameters:** bound into a validated record with `@ModelAttribute`. The SQL `WHERE` clause is joined from fixed fragments, with every value a bind parameter. `%`, `_` and `\` in name and venue are escaped so they match literally.
- **Cross-table SQL:** `EventRepository.confirmedTickets` reads `bookings`. It lives in the event package so the event service does not depend on the booking package, which already depends on events.
- **Migration numbering:** the seat cap became V4 and the soft delete V5, the order in which their tests drove them.
- **Login timing:** an unknown email is checked against a placeholder BCrypt hash, so failed logins cost the same whatever the email (Phase 2 review).
- **Cut list:** nothing was cut. Pagination (T3.2), CORS (T3.9) and the coverage gate (T3.10) were all built.

## D-19 Frontend design direction: "box office ticket"

- **How it was chosen:** ui-ux-pro-max's design-system search for an event ticketing product recommended "Vibrant & Block-based" (bold, high contrast, geometric) with Righteous for display and Poppins for body, for music and entertainment. Its palette, a near-black navy with a green call to action, is the generic dark-dashboard default, so the palette was replaced and the style and type kept.
- **Choice:** a box-office ticket on warm paper, in a light theme, because people book tickets in ordinary daylight on phones and laptops.
  - Colours: paper `#FAF6EE`, ink `#16161D`, marigold `#F5B700` as a fill with ink text, electric indigo `#4338CA` for primary actions (white text, about 7.6:1), and semantic red and green, always with a text label.
  - Signature: each event card is a ticket stub. A date stub (big day, month, weekday) sits on one side of a perforated tear line with notched edges. Prices use tabular figures, and the quantity picker reads "Admit N".
  - Type: Righteous for display, Poppins for body, both self-hosted through Fontsource, so no runtime call to Google.
  - Icons: Phosphor (`@phosphor-icons/react`), the skill's default set, in one stroke weight.
- **Impeccable context:** `PRODUCT.md` records product truth. Facts are marked *(inferred)* because the developer asked for decisions rather than an interview. The direction above is pinned, so Impeccable's concept roll is skipped, as its playbook allows for a pinned direction. A `DESIGN.md` was planned from the built screens at the end; **it was not generated**. The design is recorded here, in D-21 and in `PRODUCT.md`, and the screens themselves are in `docs/screenshots/`.

## D-21 Frontend audit, polish and walkthrough (Phase 3)

- **Impeccable audit of the running app: 14/20 (Good).** Accessibility 3, performance 3, theming 3, responsive 2, integrity 3. The rendered scan and the detector found no other mechanical issues.
- **Fixed test-first** (commit `121f1d6`):
  - the "To" date input spilled out of its column at 360 px;
  - the phone header wrapped raggedly, and nav links were 36 px tall;
  - the search panel filled the first phone screen, so filters now sit behind "More filters" below `md`;
  - "Sold out" was printed twice on one card;
  - event titles skipped a heading level;
  - gray tagline text sat on marigold;
  - a global reduced-motion kill switch was replaced by dropping only the press-scale.
- **Kept on purpose:** the detector's `cream-palette` warning. The warm paper is the pinned "box office ticket" direction (D-19), and Impeccable's own rule is that a pinned brief wins over a saturated-pattern warning.
- **/review findings, fixed test-first:**
  - a `Math.floor` mutant in `toPaise` survived all tests, so a ₹19.99 case was added;
  - the cancel and delete confirmation question was not announced with its buttons, so they are now a labelled group;
  - booking the last seat hid the "Booked" confirmation;
  - the phone header took three rows with long names;
  - two form tests needed more than Vitest's 5 s under load, so `testTimeout` is now 15 s.
- **/review, deferred:**
  - `BookAction` reads the clock during render: a stale "Book" only lasts until the server's 409 `EVENT_ALREADY_STARTED`, which is shown.
  - `useLoader` sets "loading" inside an effect, which is intended.
  - After a session ends, login returns to the events page rather than the previous page.
- **API:** no bug found. The client's millisecond day bounds and inclusive price filters were checked against the live API.
- **Playwright walkthrough** (`frontend/e2e/walkthrough.spec.ts`): register, wrong password, admin creates four events, search, book, sold out, My Bookings, cancel, edit, add seats, a refused delete and a successful one. Then every screen at 360, 768 and 1280 px, with checks that nothing scrolls sideways and no input spills out of its form. Screenshots are in `docs/screenshots/`. The run expects an empty database (`frontend/e2e/README.md`).

## D-20 Frontend technical decisions

- **Stack:** React, TypeScript, Vite, Tailwind CSS v4 (`@tailwindcss/vite`) and React Router. **No state or data library:** auth lives in one React context, and each screen loads its data with a small `useEffect` hook. Nothing so far needs caching or cross-screen sharing that would justify TanStack Query or Redux.
- **API client:** one `fetch` wrapper (`src/api/client.ts`) that adds the bearer token, except on `/api/auth/register` and `/api/auth/login`, which never receive a stored token. Every non-2xx answer becomes an `ApiError(status, code, detail, fieldErrors)`. A network failure becomes `ApiError(0, "NETWORK_ERROR", …)`, and a body that is not problem+json keeps its status with code `UNKNOWN_ERROR`.
- **Session:** only a 401 whose code is `UNAUTHENTICATED` ends the session. `INVALID_CREDENTIALS` is a form error. The token is kept in `localStorage` with its `expiresAt` (D-05); an expired token is dropped on load.
- **Money:** the API sends prices as JSON numbers with at most 2 decimals. The client converts them once to integer paise (`Math.round(n * 100)`, exact for 2-decimal values under 10^13), multiplies in paise, and formats with `Intl.NumberFormat("en-IN", { currency: "INR" })`. So 0.10 × 3 shows ₹0.30, not ₹0.30000000000000004.
- **Time:**
  - Every time sent to the API is an ISO-8601 string with an offset: `toISOString()`, which ends in `Z`.
  - A `to` date filter covers the whole chosen day: it is sent as the last millisecond of that local day.
  - The edit form sends the event's original `startsAt` string unchanged unless the user edits that field, so an untouched start never trips the "a changed start must be in the future" rule (E7).
- **Dev server:** Vite on port 5173 with `strictPort`, proxying `/api` to `http://localhost:8080`, so the browser makes same-origin calls and needs no CORS.
- **Tests:** Vitest with jsdom, React Testing Library and user-event, plus `@vitest/coverage-v8`. Component tests mock the API module, and API-client tests stub `fetch`. Playwright drives the running app for the end-to-end walkthrough and the screenshots in `docs/screenshots/`.
- **OneDrive:** OneDrive was not running when the frontend was scaffolded (checked with `Get-Process`), so `frontend/node_modules` stays a normal folder; the planned junction (D-04) would only add complexity. If OneDrive is started later, pause syncing before `npm install`.

## D-18 Co-author trailer address is noreply@anthropic.com

- **Change:** every AI-assisted commit ends with `Co-authored-by: Claude <noreply@anthropic.com>`. Until 12 Dec 2026 the trailer was `Co-authored-by: Claude <AI@users.noreply.github.com>`. The setting is `attribution.commit` in `.claude/settings.local.json`.
- **Reason:** GitHub maps `AI@users.noreply.github.com` to the GitHub account whose username is `AI`, an unrelated user. Every AI-assisted commit was therefore credited to a stranger's profile. `noreply@anthropic.com` is the address Claude Code's own default trailer uses for Claude, so it attributes the work to the tool that did it.
- **Brief:** the brief requires the AI to be added as a co-author after two blank lines. Its `AI Tool Name <AI@users.noreply.github.com>` is an example form, so the requirement is still met. The format (two blank lines, then the trailer as the last line) is unchanged.
- **History rewritten once, 12 Dec 2026:** the address was first switched only for new commits, leaving 57 older commits with the old one. GitHub's contributors page still credited those commits to the user `AI`, so the developer approved a one-time exception to CLAUDE.md rule 2. `git filter-repo --refs main --preserve-commit-hashes` replaced only the exact trailer line in each message. Authors, committers, dates, commit order, the two blank lines before the trailer and every file tree are unchanged; each rewritten commit was checked to have the same tree as its original. `main` moved from `7f7a9a0` to `d9fe3fd` with `--force-with-lease`.
- **Consequences:** every commit hash changed. Hashes quoted in transcripts written before the rewrite, and in older commit messages, are the old ones; match those commits by subject and date. The body of the commit that first switched the address still quotes the old address in prose, because the rewrite changed trailer lines only.

## D-16 Phases 1 and 2 share one transcript

- **Fact:** Phase 2 was started in the **same** Claude Code session as Phase 1 (`f8a40809`). At the start of Phase 2, that session's `.jsonl` was the only one in the project folder, and it was still being written.
- **Conflict:** the Phase 2 instructions say to copy the finished Phase 1 transcript, and also never to touch the agent's own session. The Phase 1 transcript *is* the running session, so copying it now would copy an incomplete, live file.
- **Choice:** don't copy it in Phase 2. The next phase, run in a **new** session, copies `f8a40809` (now covering Phases 1 and 2) as its first task, with the same redaction rules.
- **Reason:** this follows the stricter rule (never touch your own session), and it keeps the transcript complete and unedited.
- **Superseded at the start of Phase 3 (12 Dec 2026):** the developer adds **all** transcripts to `prompts/` at the end of the project. No agent session reads, copies or edits any transcript, its own included, or anything under `.claude/projects`, so T0.1 and T5.4 are no longer agent tasks. Sessions known so far:
  - `f8a40809`: Phases 1 (planning), 2 (backend) and 3 (frontend). Phase 3 was asked to run in a new session, but it arrived in this same session; it touches no transcript.
  - A separate Claude Code session on 12 Dec 2026, around 20:30 IST, that rewrote the co-author trailers (D-18, commit `ff8def6`). Its session id is known to the developer.
  - The claude.ai chat used to plan the prompts for each phase.

## D-22 Deployment, CI and the test report (Phase 4)

### CI (GitHub Actions, `.github/workflows/ci.yml`)
- **Three parallel jobs** on every push and pull request:
  - **backend:** `./mvnw verify` on Ubuntu with Temurin 21;
  - **frontend:** `npm ci`, tests with coverage, type check, build;
  - **e2e:** PostgreSQL 17, the API jar and the Vite dev server started in the job, then the Playwright walkthrough.
  Maven and npm are cached, and every job uploads its reports as artifacts.
- **Secrets in CI:** the database password, `JWT_SECRET` and the admin password are generated with `openssl rand` at run time and masked with `::add-mask::` before use. No repository secret is needed.
- **PostgreSQL** is started with `docker run` in a step rather than as a `services:` container. A service container starts before the steps run, so it could not use a password generated in a step.
- **No silent skips:** the walkthrough skips itself locally when `ADMIN_EMAIL` or `ADMIN_PASSWORD` is missing, but throws when `CI` is set. The job also reads Playwright's JSON stats and fails if any test was skipped or none ran.
- **Relative dates:** the walkthrough's event dates are 60 to 86 days from today instead of fixed 2027 dates, so it keeps working after they pass.

### Deployment (Vercel Services + Neon)
- **What was built:** the first choice from D-13 worked inside its timebox, so Render was not needed. It is one Vercel project with two services in `sin1` (Singapore), declared in `vercel.json`:
  - `frontend`: the Vite build, with a service-scoped rewrite to `index.html` so deep links such as `/bookings` survive a reload;
  - `backend`: the Spring Boot API as a container (`runtime: container`, `backend/Dockerfile`).
  Top-level rewrites send `/api/(.*)` to the backend and everything else to the frontend. Vercel Services is **beta**.
- **Container:** two stages (JDK build with the Maven wrapper, then JRE), a non-root user, `PORT=8080`. `-XX:TieredStopAtLevel=1` shortens JVM start, which matters because the container scales to zero.
- **Database:** Neon, PostgreSQL 17, `aws-ap-southeast-1`, created with `neonctl`. It uses the **direct** (non-pooler) host with `sslmode=require`, written as a JDBC URL with a separate user and password. HikariCP is capped at 5 connections. Flyway migrates on start.
- **Handling secrets:** `neonctl` output, the generated `JWT_SECRET`, the demo admin password and the seed user's password were written straight to gitignored files under `.local/`. From there they were piped through stdin into `vercel env add` (production; database values and the JWT secret as Sensitive). None was printed. Deploys are redeploys of Git-built deployments, never uploads of the working tree, which holds `.local/` and `backend/.env`.
- **`FRONTEND_ORIGINS`:** set to the exact live origin. Behind Vercel's proxy, Spring sees a different host, so it treats the browser's `Origin` header on a POST as cross-origin. The first live check failed with 403 on register because the variable had been added after the running deployment was built. A redeploy fixed it. Consequence: a preview deployment's own URL would be refused on POST (inferred, not tested). Setting `server.forward-headers-strategy` so Spring trusts Vercel's forwarded host would remove the need for the exact origin; it is deferred because it changes request handling and would need its own tests.
- **Demo admin (public, by design):** `demo-admin@example.com` with a password generated for this purpose, set before the first start (the bootstrap never resets an existing password). It is published in the README so reviewers can try the admin screens. This is the one deliberate exception to the no-secrets rule (CLAUDE.md rule 8, SPEC X7): it guards only demo data and is used nowhere else.
- **Seed:** `scripts/seed-demo.mjs`, run through the public API with credentials from the environment, creates six events 45 to 120 days ahead. A separate seed user, whose password is not published, books one ticket on each key event, so the public admin cannot delete them (E12), and books every seat of one event so it shows as sold out. Re-running reuses existing events and bookings (checked twice locally).
- **Live verification:** `frontend/e2e-live/live-check.spec.ts` (run with `playwright.live.config.ts` and `LIVE_URL`) covers:
  - as a new user: register, log in, search, book, reload a deep link, cancel;
  - as the demo admin: create, edit, add seats, delete, and a refused delete.
  It cleans up its booking and event. It is kept out of `e2e/`, whose walkthrough needs an empty database and must never run against the live site.
- **Response times** (from India, 13 Dec 2026): warm API call with a query, median about 255 ms; static page about 160 ms; cold start after 16 idle minutes: **9.4 s** for the first API response (9.2 s after the first deploy), then 0.5 s for a first login that woke Neon. The `X-Vercel-Id` header shows API requests served in `sin1`, entering at the Mumbai edge (`bom1`).
- **Review (`/review` on the Phase 4 changes):** every push to `main` now keeps its own CI result (only superseded pull-request runs are cancelled); the preview-URL CORS limit is marked as inferred; the forwarded-header fix is deferred, as noted above. No secret was found in the changes, and a gitleaks scan of the history found none.

### Test report (`docs/test-report/`)
- **What is included:** the backend Surefire/Failsafe HTML report and JaCoCo HTML/CSV, the frontend V8 coverage HTML, and a Markdown summary.
- **No HTML report for Vitest's test list:** that needs the `@vitest/ui` dependency. The summary lists the tests per file instead.
- **Scrubbed:** absolute local paths in `coverage-summary.json` were made repository-relative, and JaCoCo's session page (which records the host name) was left out.
- **Kept from `.gitignore`:** the root ignore rule `coverage/` was anchored to `/frontend/coverage/`, so the snapshot is not dropped.

## D-23 UI revamp: refining the box office ticket (Phase 5)

- **Scope:** UI and interaction only, on branch `ui-revamp`, merged with `--no-ff`. No endpoint, data, API or backend change; `SPEC.md` is unchanged and every U rule still holds. The fonts (Righteous, Poppins) are unchanged.
- **How it was chosen:** ui-ux-pro-max's colour search for ticketing returned the same generic dark navy D-19 had already rejected, so only its rule (an event colour per theme, green for available, red for sold out) was kept. Impeccable ran one short shape pass (Operate mode: refine the pinned D-19 direction, do not replace it), then animate, delight and bolder, then an audit and polish. Its detector found nothing in the changed files.
- **Category accents:** one fill per category under ink text: concert `#F5B700` (the old marigold), conference `#5EC8E5`, sports `#FF8A5B`, theatre `#D3A6F2`, other `#8DD7A0`. Ink on each is 7.7:1 or more; the category chips use a 35% tint (13.4:1 or more). Every new text pair passes AA: the lowest is the existing green "N seats left" at 4.93:1.
- **Ticket cards:**
  - Half-circle notches where the tear line meets the edge. The stub's breakpoint now matches the cards' `sm:flex-row` (640 px); from 640 to 767 px the dashed line had run along the wrong edge.
  - A lift of 4 px on hover and on focus-within (transform only), with none when reduced motion is requested. Nothing exists only on hover.
  - A SOLD OUT corner ribbon, hidden from screen readers. The disabled Book button keeps its visible "Sold out" reason, so D-21's "said once" still holds for what a screen reader hears; the ribbon is a deliberate visual repeat that the brief asked for.
  - "Only N left" at 10 seats or fewer, in a marigold pill that pulses three times and then stays still.
  - "Starts in 3d 4h" from `startsAt` and the browser clock. It only shapes text; the server still decides B4.
  - A started event, and a booking whose event has started, lose their colour, shadow and lift.
  - No seats meter: the data has no total capacity.
- **The booking moment:**
  - The Admit-N picker shows a stub preview with the exact total, and its quantity field takes focus when it opens. Before this, focus fell to the page body, a Phase 3 gap the audit found.
  - A successful booking opens a native `<dialog>` with `showModal()`, portalled to `<body>`. Native, because the top layer, the inert page, focus containment and Escape come free, with no dependency. It is built only from the booking response: event, venue, local date, tickets, total, `#id` and status. It is named by the event and described by "Booking confirmed". A refused booking opens nothing. The inline "Booked N tickets." message stays.
  - The barcode is SVG bars seeded by the booking id: decorative, `aria-hidden`, encoding nothing.
  - The dialog never closes by itself. Add to wallet or Escape closes it, and it shrinks into the My bookings link through the Web Animations API (one translate-and-scale keyframe pair with opacity). Focus returns to Book, or to the confirmation once Book is disabled. With reduced motion it fades for 160 ms.
  - **No animation library:** one keyframe pair and a few CSS keyframes did not justify one. The whole phase adds about 4.3 kB gzipped (JS 96.02 → 98.53 kB, CSS 5.39 → 7.15 kB) and no dependency.
- **Wallet count:** a `WalletProvider` inside `AppShell` asks `GET /api/bookings/me` when the shell mounts, and again after each booking and cancellation. It counts the bookings that `canCancel` accepts: confirmed, with an event that has not started. A request counter drops stale answers, and any failure, including an unexpected body, leaves the count empty and the page working. The link keeps its name "My bookings"; the count is its accessible description ("2 upcoming bookings") and an `aria-hidden` badge that pops when the count changes or a ticket lands.
- **My bookings:** a plain `<ul role="list">` (Safari drops list semantics once `list-style` is none) inside a dark wallet with stitched edges. Order and controls are unchanged. A cancelled booking is greyed and stamped VOID (`aria-hidden`, opaque so it covers the stub's date, which the body repeats). The stamp lands once, and only when the cancel happens on that page. The seats-released message is unchanged.
- **Loading, entrance, empty, header:** loading shows four skeleton tickets, hidden from screen readers, behind a visually hidden `role=status` label. Lists rise in 45 ms apart, capped at 270 ms. Empty states are a dashed ticket outline with an icon, with the copy unchanged. The header has a larger brand and a static perforated edge.
- **Motion rules:** only transform and opacity animate. With reduced motion: fades or nothing; the lift, stagger, pulse and skeleton shimmer stop. Walkthrough screenshots use Playwright's `animations: 'disabled'`, so they show settled screens.
- **Tests:** new behaviour went test → feat (→ refactor). jsdom lacks modal dialogs, `matchMedia` and Web Animations: `setup.ts` stands in for `showModal`/`close`, and the motion tests stub the other two. The wallet tests use a small in-memory fake API. The header's extra request would have shifted the ordered stubs in older tests that render the shell, so admin tests use `stubShellFetch` (it answers that request outside their sequence), and the one My Bookings test that counted calls now checks the POST itself. No assertion was weakened. The walkthrough and live check close the ticket.
- **Review (`/review`) and audit:** the review asked for the dialog's description and `role="list"`; both were fixed test-first. Mutation checks (removing the reduced-motion branch, or the focus return) each turned tests red.
- **Cut:** nothing from slices 0 to 4. As the brief said, toasts, route transitions, filter animations, card expansion, a fanned wallet, a tear animation and admin slide-overs were not built. The admin screens only picked up the new colours. Two small things were dropped after looking: notches on the dialog (they read as bumps against the backdrop) and on the empty state.
- **Follow-up after the merge: a sticky header.** At first the header scrolled away, so a ticket closed lower down the page flew out of the top of the window. The header is now `position: sticky`, so the wallet is always on screen. Sticky headers can hide keyboard focus (WCAG 2.4.11), so `html` has `scroll-padding-top` set to the header's height plus 1rem. The header wraps to two rows on phones, so a small `ResizeObserver` hook publishes its height as `--header-height`. The walkthrough now tabs 30 times forward and 30 back at 360, 768 and 1280 px and checks two things after each key: the header is at the top, and it does not cover the focused control. With the scroll padding removed, the check fails at 360 px ("Book hidden under the header"). The cost is about 111 px of a phone screen kept for the header.
- **Known limits:**
  - Lint shows 7 warnings, all of kinds deferred since D-21: `Date` read during render, fast-refresh notes on files that export a hook, and `useLoader`.
  - **The two backend CI failures (runs 13 and 15) were not tests.** Read with `gh` after the merge, both logs stop 0.2 s into `./mvnw -B verify` with `wget: Failed to fetch …/apache-maven-3.10.3-bin.zip`. The Maven wrapper downloads Maven itself, and that download from Maven Central failed, before anything compiled. `setup-java`'s maven cache keeps `~/.m2/repository` but not the wrapper's distribution, so every run fetched Maven again. Both jobs that run `mvnw` now cache `~/.m2/wrapper` and fetch Maven in a separate step with up to three tries. There was no flaky test to fix and no application bug. Why Maven Central refused those two requests is unknown; the log shows no HTTP status.
  - The first two red steps were pushed and their CI runs failed as expected; later red steps were pushed together with their green step.

---

### Sources checked

- Spring Boot managed dependency versions (4.2.0): https://docs.spring.io/spring-boot/appendix/dependency-versions/coordinates.html
- Spring Boot Flyway how-to: https://docs.spring.io/spring-boot/how-to/data-initialization.html
- Spring Security JWT resource server: https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html
- `NimbusJwtEncoder` (7.x API): https://docs.spring.io/spring-security/reference/api/java/org/springframework/security/oauth2/jwt/NimbusJwtEncoder.html
- Spring Boot Testcontainers support: https://docs.spring.io/spring-boot/reference/testing/testcontainers.html
- Claude Code settings (`attribution`): https://code.claude.com/docs/en/settings
- Neon regions (Neon connector `list_regions`), connection pooling: https://neon.com/docs/connect/connection-pooling, scale to zero: https://neon.com/docs/introduction/scale-to-zero
- Vercel Services and the container runtime (Phase 4, via the Vercel connector's documentation search): https://vercel.com/docs/services, https://vercel.com/docs/functions/runtimes/container
- Vercel Vite SPA rewrites: https://vercel.com/docs/frameworks/frontend/vite; container runtime: https://vercel.com/docs/functions/runtimes/container; Services: https://vercel.com/docs/services; limits: https://vercel.com/docs/functions/limitations
- Render free tier: https://render.com/docs/free; Koyeb instances: https://www.koyeb.com/docs/reference/instances

# Spec: Event Ticket Booking System, V1

Status: approved 12 Dec 2026, recorded in `docs/decisions.md` D-14. Reasons for every choice below are in `docs/decisions.md` (D-xx).

## 1. Objective

A full-stack app where **users** register, log in, browse and search upcoming events, book tickets and cancel their own bookings, and **admins** also create, edit and delete events and add seats. The brief assesses TDD (a visible red-green-refactor history), clean code, correctness under concurrent booking, and transparent AI use.

**Success:** every rule in §4 has a passing automated test. A reviewer can clone the repo, follow the README and run both apps and the test suite. The brief-to-rule-to-task table in `PLAN.md` has no gaps.

## 2. Tech stack

| Part | Choice |
|---|---|
| API | Java 21, Spring Boot 4.2.x (Web MVC, Security with OAuth2 Resource Server JWT, Validation, JDBC `JdbcClient`), Flyway, Maven Wrapper |
| Database | PostgreSQL. Local tests use Testcontainers; the deployed database is Neon, region `aws-ap-southeast-1` |
| API tests | JUnit Jupiter 6 (managed by Boot 4.2), AssertJ, Mockito, Spring Security Test, Testcontainers 2, JaCoCo |
| SPA | React + TypeScript + Vite + Tailwind CSS, React Router |
| SPA tests | Vitest + React Testing Library; Playwright for end-to-end tests (cuttable) |

## 3. API

Base path `/api`. JSON in and out. Errors are `application/problem+json` (§5).

**Auth column:**
- *public*: no token needed.
- *user*: any valid token (`USER` or `ADMIN`).
- *admin*: a token with role `ADMIN`.

Every *user* and *admin* endpoint also returns `401 UNAUTHENTICATED` (missing, invalid or expired token). Every *admin* endpoint returns `403 FORBIDDEN` for a `USER`. Those two are not repeated in the tables below.

### 3.1 Auth

| Method, path | Auth | Request | Success | Errors |
|---|---|---|---|---|
| `POST /api/auth/register` | public | `{name, email, password}` | `201` `AuthResponse` | 400 `VALIDATION_FAILED`, 400 `MALFORMED_REQUEST`, 409 `EMAIL_ALREADY_REGISTERED` |
| `POST /api/auth/login` | public | `{email, password}` | `200` `AuthResponse` | 400 `VALIDATION_FAILED`, 400 `MALFORMED_REQUEST`, 401 `INVALID_CREDENTIALS` |

`AuthResponse` = `{ "token": "<jwt>", "tokenType": "Bearer", "expiresAt": "2026-12-12T15:00:00Z", "user": { "id": 1, "name": "Asha", "email": "asha@example.com", "role": "USER" } }`

### 3.2 Events

| Method, path | Auth | Request | Success | Errors |
|---|---|---|---|---|
| `GET /api/events` | user | query `page`, `size` | `200` `Page<Event>` | 400 `VALIDATION_FAILED` |
| `GET /api/events/search` | user | query `name`, `venue`, `category`, `from`, `to`, `minPrice`, `maxPrice`, `page`, `size` (all optional) | `200` `Page<Event>` | 400 `VALIDATION_FAILED` |
| `POST /api/events` | admin | `EventCreate` | `201` `Event`, `Location: /api/events/{id}` | 400 `VALIDATION_FAILED`, 400 `MALFORMED_REQUEST`, 409 `EVENT_CODE_TAKEN` |
| `PUT /api/events/{id}` | admin | `EventUpdate` | `200` `Event` | 400 `VALIDATION_FAILED`, 400 `MALFORMED_REQUEST`, 404 `EVENT_NOT_FOUND`, 409 `EVENT_CODE_TAKEN` |
| `DELETE /api/events/{id}` | admin | none | `204` (soft delete) | 404 `EVENT_NOT_FOUND`, 409 `EVENT_HAS_BOOKINGS` |
| `POST /api/events/{id}/add-seats` | admin | `{ "seats": 50 }` | `200` `Event` | 400 `VALIDATION_FAILED`, 400 `MALFORMED_REQUEST`, 404 `EVENT_NOT_FOUND`, 409 `SEAT_LIMIT_EXCEEDED` |

- `EventCreate` = `{ code, name, venue, category, startsAt, ticketPrice, seatsAvailable }`
- `EventUpdate` = `{ code, name, venue, category, startsAt, ticketPrice }`. A `seatsAvailable` field, if sent, is ignored.
- `Event` = `{ "id": 7, "code": "COLDPLAY-MUM-25", "name": "…", "venue": "…", "category": "CONCERT", "startsAt": "2026-12-20T14:00:00Z", "ticketPrice": 1499.50, "seatsAvailable": 120 }`
- `Page<T>` = `{ "items": [T…], "page": 0, "size": 20, "totalItems": 42, "totalPages": 3 }`

### 3.3 Bookings

| Method, path | Auth | Request | Success | Errors |
|---|---|---|---|---|
| `POST /api/events/{id}/book` | user | `{ "tickets": 2 }` | `201` `Booking` | 400 `VALIDATION_FAILED`, 400 `MALFORMED_REQUEST`, 404 `EVENT_NOT_FOUND`, 409 `EVENT_ALREADY_STARTED`, 409 `INSUFFICIENT_SEATS` |
| `GET /api/bookings/me` | user | none | `200` `Booking[]` | none beyond 401 |
| `POST /api/bookings/{id}/cancel` | user | none | `200` `Booking` (status `CANCELLED`) | 404 `BOOKING_NOT_FOUND`, 403 `NOT_BOOKING_OWNER`, 409 `BOOKING_ALREADY_CANCELLED`, 409 `EVENT_ALREADY_STARTED` |

`Booking` = `{ "id": 3, "event": { "id": 7, "code": "…", "name": "…", "venue": "…", "startsAt": "…Z" }, "tickets": 2, "unitPrice": 1499.50, "totalPrice": 2999.00, "status": "CONFIRMED", "bookedAt": "…Z", "cancelledAt": null }`

A path id that is not a number returns 400 `VALIDATION_FAILED`. An unknown route returns 404 `NOT_FOUND`. A known path with the wrong method returns 405 `METHOD_NOT_ALLOWED`. A body that is not JSON returns 415 `UNSUPPORTED_MEDIA_TYPE`.

## 4. Business rules (each one is tested)

### Auth (A)
- **A1** Registering with a valid name, email and password creates a user and returns `201` with a token and the user.
- **A2** A registered user's role is always `USER`. A `role` field in the request is ignored. No endpoint creates or promotes an admin.
- **A3** The email is trimmed and lower-cased before storing. Registering an email that already exists (case-insensitive) → 409 `EMAIL_ALREADY_REGISTERED`, and no user is created.
- **A4** Validation → 400 `VALIDATION_FAILED`, with one entry per bad field in `errors`:
  - `name` must be 1–100 characters and not blank.
  - `email` must be well-formed and at most 254 characters.
  - `password` must be 8–72 characters and at most 72 bytes in UTF-8.
- **A5** Passwords are stored only as BCrypt hashes. No response ever contains a password or a hash.
- **A6** Login with a correct email and password → `200` with a token. A wrong password **or** an unknown email → 401 `INVALID_CREDENTIALS`, with the same message for both. Both cost one BCrypt check, so response time does not reveal which emails are registered.
- **A7** The token is an HS256 JWT. `sub` = user id, `role` = the user's role, and `exp` is 60 minutes after it was issued. The signing secret comes from `JWT_SECRET` (at least 32 bytes); the app does not start without it.
- **A8** A protected endpoint called without a token, or with a malformed, wrongly signed or expired token → 401 `UNAUTHENTICATED`.
- **A9** A `USER` calling an admin-only endpoint → 403 `FORBIDDEN`, and nothing changes.
- **A10** On startup, if `ADMIN_EMAIL` and `ADMIN_PASSWORD` are set and no user has that email, an `ADMIN` user is created (name from `ADMIN_NAME`, default "Admin"). If the email already exists, nothing changes. This includes the case where another instance created it a moment earlier: the insert is `ON CONFLICT DO NOTHING`, so startup never fails on it.

### Events (E)
- **E1** An admin creates an event with a valid body → `201`, a `Location` header, and the event in the body.
- **E2** Event validation on create and update → 400 `VALIDATION_FAILED`, with field errors:
  - `code`: 3–20 characters of `A–Z 0–9 -`. Trimmed and upper-cased before checking.
  - `name` and `venue`: 1–120 characters, not blank.
  - `category`: one of `CONCERT, CONFERENCE, SPORTS, THEATRE, OTHER`. Input is case-insensitive.
  - `startsAt`: ISO-8601 with an offset. On create it must be strictly after now (judged by the application clock, so checked in the service). On update, see E7. A value without an offset cannot be parsed at all, so it is 400 `MALFORMED_REQUEST` naming `startsAt` in `errors`.
  - `ticketPrice`: 0 to 1,000,000, with at most 2 decimal places.
  - `seatsAvailable` (create only): a whole number, 0 to 1,000,000.
- **E3** Creating an event with a code that already exists on a non-deleted event (case-insensitive) → 409 `EVENT_CODE_TAKEN`, and no event is created. The code of a deleted event may be reused. A database partial unique index (`WHERE deleted_at IS NULL`) backs this, so concurrent creates with the same code also produce one 409.
- **E4** `GET /api/events` returns only non-deleted events with `startsAt > now`, sorted by `startsAt` ascending then `id`, and paginated: `page` ≥ 0 (default 0), `size` 1–100 (default 20). Out-of-range paging → 400 `VALIDATION_FAILED`.
- **E5** Search filters are all optional and combine with AND:
  - `name` and `venue`: case-insensitive "contains" matches; `%` and `_` are matched literally.
  - `category`: exact match.
  - `from`/`to`: inclusive bounds on `startsAt`.
  - `minPrice`/`maxPrice`: inclusive bounds on `ticketPrice`.
  - Results are upcoming, non-deleted events only, with E4's sort and pagination. No filters gives the same result as E4.
- **E6** Search with `from > to`, `minPrice > maxPrice`, a negative price, an unknown category or a date without an offset → 400 `VALIDATION_FAILED`.
- **E7** `PUT` replaces `code, name, venue, category, startsAt, ticketPrice` (validated as in E2) and returns the updated event. `PUT` never changes `seatsAvailable`. If `startsAt` is **unchanged** it is accepted even when the event has already started, so an admin can fix a typo in a past or running event. A **changed** `startsAt` must be strictly after now.
- **E8** `PUT` with a code used by **another** non-deleted event → 409 `EVENT_CODE_TAKEN`. Keeping the event's own code is allowed.
- **E9** `PUT`, `DELETE`, `add-seats` or `book` on an event id that does not exist **or is deleted** → 404 `EVENT_NOT_FOUND`.
- **E10** Changing an event's price does not change any existing booking's `unitPrice` or `totalPrice`.
- **E11** `DELETE` on an event with no `CONFIRMED` bookings → `204`. It is a **soft delete**: `deleted_at` is set, the row stays, and the event disappears from list and search (E4, E5). Its cancelled bookings stay visible in the owner's My Bookings (B8).
- **E12** `DELETE` on an event with at least one `CONFIRMED` booking → 409 `EVENT_HAS_BOOKINGS`, and nothing changes. A booking and a delete racing for the same event are serialised by a row lock.
- **E13** `add-seats` with `seats` a whole number from 1 to 1,000,000 → `seatsAvailable` increases by exactly that amount (relative update under a row lock) and the updated event is returned. Invalid `seats` → 400, and the seats do not change. If `seatsAvailable` plus `seats` plus the tickets held by `CONFIRMED` bookings would exceed **1,000,000** → 409 `SEAT_LIMIT_EXCEEDED`, and the seats do not change. Confirmed tickets count because a cancellation returns them, and that return must never break the cap.
- **E14** `seatsAvailable` is always between 0 and 1,000,000. A database `CHECK` constraint backs this.

### Bookings (B)
- **B1** Any authenticated user (`USER` or `ADMIN`) books `tickets` for an event that has not started, where 1 ≤ `tickets` ≤ `seatsAvailable` → `201` with the booking. The event's `seatsAvailable` decreases by `tickets`.
- **B2** `tickets` missing or below 1 → 400 `VALIDATION_FAILED`. `tickets` not a JSON integer (e.g. `2.5`, `"2"`, `true`) → 400 `MALFORMED_REQUEST`. In both cases the seats do not change and no booking is stored.
- **B3** `tickets` > `seatsAvailable`, including a sold-out event → 409 `INSUFFICIENT_SEATS`. The seats do not change and no booking is stored.
- **B4** Booking an event whose `startsAt` ≤ now (server clock) → 409 `EVENT_ALREADY_STARTED`, and nothing changes.
- **B5** A successful booking stores the user, the event, `tickets`, `unitPrice` (the event's price at booking time), `totalPrice = unitPrice × tickets` (exact decimal), `bookedAt` (server clock, UTC) and status `CONFIRMED`.
- **B6** The seat decrement and the booking insert commit together or not at all.
- **B7** Concurrent bookings never oversell. With S seats and N > S concurrent one-ticket requests, exactly S succeed, N − S get 409 `INSUFFICIENT_SEATS`, and `seatsAvailable` ends at 0.
- **B8** `GET /api/bookings/me` returns only the caller's bookings (confirmed and cancelled), newest first, each with an event summary. This includes cancelled bookings for events that were later deleted.
- **B9** The owner cancels their `CONFIRMED` booking before the event starts → `200`. The status becomes `CANCELLED`, `cancelledAt` is set, and the event's `seatsAvailable` increases by the booking's `tickets`, all in one transaction.
- **B10** Cancelling a booking made by someone else, even as an admin → 403 `NOT_BOOKING_OWNER`, and nothing changes.
- **B11** Cancelling a booking that is already `CANCELLED` → 409 `BOOKING_ALREADY_CANCELLED`, and the seats do not change.
- **B12** Cancelling when the event's `startsAt` ≤ now → 409 `EVENT_ALREADY_STARTED`, and nothing changes.
- **B13** Two concurrent cancellations of the same booking: exactly one succeeds, the other gets 409 `BOOKING_ALREADY_CANCELLED`, and the seats are returned exactly once.
- **B14** Cancelling a booking id that does not exist → 404 `BOOKING_NOT_FOUND`.

### Cross-cutting (X)
- **X1** Every error response uses the shape in §5, with `status`, `title`, `detail` and `code`. Validation errors add `errors: [{field, message}]`. This includes 401 and 403 from the security layer.
- **X2** Malformed JSON, or a value of the wrong JSON type or format → 400 `MALFORMED_REQUEST`. When the parser can tell which property failed, `errors` names it.
- **X3** Timestamps in responses are ISO-8601 UTC (`Z`). Inputs must carry an offset. The API server's `Clock` is the only authority for "now". It ticks in whole microseconds, the precision PostgreSQL stores, so a returned time equals the same time read back later.
- **X4** Money is exact decimal with 2 places, currency INR. No floating point is used anywhere in the API or the database.
- **X5** Unexpected failures → 500 `INTERNAL_ERROR`, with no stack trace, SQL or class names in the body.
- **X6** CORS allows only the origins in `FRONTEND_ORIGINS` (default `http://localhost:5173`).
- **X7** The database URL and credentials, `JWT_SECRET` and the admin credentials come only from the environment. None are committed, with one deliberate exception: the live demo's admin login (`demo-admin@example.com`) is published in the README so reviewers can try the admin screens. It guards only demo data and is used nowhere else (D-22).
- **X8** The server listens on the port in `PORT`, default 8080.
- **X9** A wrong HTTP method on a known path → 405 `METHOD_NOT_ALLOWED`. A request body with an unsupported content type → 415 `UNSUPPORTED_MEDIA_TYPE`. Neither becomes a 500.

### Frontend (U)
- **U1** Register and login forms validate as in A4 before sending, and show the server's field errors next to the fields.
- **U2** After login or registration the token is kept in `localStorage`. Logout clears it. Any 401 clears it and sends the user to the login page. Only logged-in users see app pages.
- **U3** The home dashboard lists upcoming events, showing name, code, venue, category, local date and time, price (₹) and seats left, with paging.
- **U4** A search and filter panel (name, venue, category, date range, price range) calls `/api/events/search` and shows an empty state when nothing matches.
- **U5** Every event has a **Book** button that lets the user choose 1 to `seatsAvailable` tickets and shows the total before confirming. The button is **disabled**, with a visible reason, when the event is sold out or has started (browser clock). On success the seat count updates. Server errors are shown.
- **U6** **My Bookings** lists the user's bookings with their status. A **Cancel** button appears only on `CONFIRMED` bookings whose event has not started. After cancelling, the status updates.
- **U7** For admins only, forms to create, edit and delete events (delete asks for confirmation) and to add seats. Admin controls are hidden from users; the server still enforces A9.
- **U8** The layout is responsive from 360 px wide to desktop, keyboard-accessible (labels, focus states, sufficient contrast), and visually polished.

### Deliverables (D)
- **D1** `README.md`: project explanation, local setup for the backend and frontend, screenshots, and a "My AI Usage" section (tools, how they were used, reflection).
- **D2** A test report: backend Surefire HTML, JaCoCo coverage and frontend Vitest results, snapshotted in `docs/test-report/` and linked from the README.
- **D3** `prompts/` holds every AI session transcript, raw (redactions only).
- **D4** The commit history shows test → feat → refactor steps. Every AI-assisted commit ends with two blank lines and the `Co-authored-by` trailer.
- **D5** (optional) A live deployment link.

## 5. Error format and codes

```json
{ "type": "about:blank", "title": "Conflict", "status": 409,
  "detail": "Only 3 seats are available for this event.",
  "instance": "/api/events/7/book", "code": "INSUFFICIENT_SEATS" }
```

| HTTP | `code` | When |
|---|---|---|
| 400 | `VALIDATION_FAILED` | Bean or parameter validation failed (`errors[]` lists the fields) |
| 400 | `MALFORMED_REQUEST` | Unparseable JSON or a wrong JSON type or format |
| 400 | `BAD_REQUEST` | Any other client error the web layer reports (fallback) |
| 401 | `UNAUTHENTICATED` | Missing, invalid or expired token |
| 401 | `INVALID_CREDENTIALS` | Login failed |
| 403 | `FORBIDDEN` | Wrong role |
| 403 | `NOT_BOOKING_OWNER` | Cancelling someone else's booking |
| 404 | `EVENT_NOT_FOUND`, `BOOKING_NOT_FOUND`, `NOT_FOUND` | Unknown (or deleted) event, unknown booking or route |
| 405 | `METHOD_NOT_ALLOWED` | Known path, wrong HTTP method |
| 409 | `EMAIL_ALREADY_REGISTERED`, `EVENT_CODE_TAKEN`, `EVENT_HAS_BOOKINGS`, `EVENT_ALREADY_STARTED`, `INSUFFICIENT_SEATS`, `BOOKING_ALREADY_CANCELLED`, `SEAT_LIMIT_EXCEEDED` | The request conflicts with the current state |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | Request body is not `application/json` |
| 500 | `INTERNAL_ERROR` | Anything unexpected |

## 6. Data model (PostgreSQL, Flyway migrations)

This is the **end state**. Migrations reach it one slice at a time (V1 users, V2 events, V3 bookings, V4 seat cap, V5 soft delete), and a pushed migration is never edited.

```sql
-- V1__users.sql
CREATE TABLE users (
  id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  name          VARCHAR(100) NOT NULL,
  email         VARCHAR(254) NOT NULL,
  password_hash VARCHAR(100) NOT NULL,
  role          VARCHAR(10)  NOT NULL DEFAULT 'USER' CHECK (role IN ('USER','ADMIN')),
  created_at    TIMESTAMPTZ  NOT NULL,
  CONSTRAINT users_email_uk UNIQUE (email),
  CONSTRAINT users_email_lower_ck CHECK (email = lower(email))            -- backs A3
);

-- V2__events.sql
CREATE TABLE events (
  id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  code            VARCHAR(20)   NOT NULL,
  name            VARCHAR(120)  NOT NULL,
  venue           VARCHAR(120)  NOT NULL,
  category        VARCHAR(20)   NOT NULL
                  CHECK (category IN ('CONCERT','CONFERENCE','SPORTS','THEATRE','OTHER')),
  starts_at       TIMESTAMPTZ   NOT NULL,
  ticket_price    NUMERIC(10,2) NOT NULL CHECK (ticket_price >= 0),
  seats_available INTEGER       NOT NULL
                  CHECK (seats_available BETWEEN 0 AND 1000000),          -- backs E14, B7
  created_at      TIMESTAMPTZ   NOT NULL,
  updated_at      TIMESTAMPTZ   NOT NULL,
  deleted_at      TIMESTAMPTZ,                                             -- soft delete, E11
  CONSTRAINT events_code_upper_ck CHECK (code = upper(code))
);
-- Codes are unique among live events only, so a deleted event's code can be reused (E3, E8).
CREATE UNIQUE INDEX events_code_live_uk ON events (code) WHERE deleted_at IS NULL;
CREATE INDEX events_starts_at_idx ON events (starts_at) WHERE deleted_at IS NULL; -- upcoming list, filters, sort

-- V3__bookings.sql
CREATE TABLE bookings (
  id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  user_id      BIGINT        NOT NULL REFERENCES users (id),
  event_id     BIGINT        NOT NULL REFERENCES events (id),   -- events are soft-deleted, so no cascade
  tickets      INTEGER       NOT NULL CHECK (tickets >= 1),
  unit_price   NUMERIC(10,2) NOT NULL CHECK (unit_price >= 0),
  total_price  NUMERIC(19,2) NOT NULL,                          -- 1,000,000 x 1,000,000 fits
  status       VARCHAR(10)   NOT NULL CHECK (status IN ('CONFIRMED','CANCELLED')),
  booked_at    TIMESTAMPTZ   NOT NULL,
  cancelled_at TIMESTAMPTZ,
  CONSTRAINT bookings_total_ck CHECK (total_price = unit_price * tickets),   -- backs B5
  CONSTRAINT bookings_cancel_ck CHECK ((status = 'CANCELLED') = (cancelled_at IS NOT NULL))
);
CREATE INDEX bookings_user_idx  ON bookings (user_id, booked_at DESC);      -- B8
CREATE INDEX bookings_event_idx ON bookings (event_id, status);             -- E12 check
```

The key statements (see D-06). These are the end state; PLAN.md reaches them test-first, starting from a naive read-then-write:
- **Book:** `UPDATE events SET seats_available = seats_available - :n, updated_at = :now WHERE id = :id AND deleted_at IS NULL AND seats_available >= :n AND starts_at > :now`, then an INSERT into `bookings`, in one transaction.
- **Delete and add-seats:** `SELECT … FOR UPDATE` on the event row first. Then count confirmed bookings, or sum their tickets for the cap, and finally update. This serialises them with bookings, which lock the same row.
- **Cancel:** `UPDATE bookings SET status='CANCELLED', cancelled_at=:now WHERE id=:id AND user_id=:uid AND status='CONFIRMED'`, then `UPDATE events SET seats_available = seats_available + :t`, in one transaction. The rule that the event has not started is checked first, inside the same transaction.

## 7. Commands (created in Phase 2 and 3)

```
cd backend && ./mvnw verify                 # unit (*Test, Surefire) + integration (*IT, Failsafe) tests, one JaCoCo report; Docker must be running
docker compose -f backend/compose.yaml up -d  # local PostgreSQL for running the app (password from POSTGRES_PASSWORD, never committed)
cd backend && ./mvnw spring-boot:run        # needs SPRING_DATASOURCE_URL/USERNAME/PASSWORD, JWT_SECRET, ADMIN_*, optional PORT (see .env.example)
cd frontend && npm ci && npm run dev        # http://localhost:5173, Vite proxies /api to :8080
cd frontend && npm test -- --coverage       # Vitest
cd frontend && npm run build                # production bundle in dist/
```

## 8. Project structure

```
backend/   src/main/java/.../{auth,event,booking,common}/   feature packages; each has controller, service, repository, dto
           src/main/resources/db/migration/                 Flyway SQL
           src/test/java/...                                unit (*Test) and integration (*IT) tests
frontend/  src/{api,auth,events,bookings,admin,components}/  feature folders; tests next to components (*.test.tsx)
docs/      decisions.md, test-report/, screenshots/
prompts/   raw AI transcripts
```

## 9. Code style

Package by feature, with layers inside each feature. Constructor injection. Java records for DTOs. No business logic in controllers. SQL lives in repositories only.

```java
// BookingService: the rule and the transaction live here; HTTP and SQL do not.
@Transactional
public Booking book(long userId, long eventId, int tickets) {
    Instant now = clock.instant();
    // Conditional UPDATE: the seat check and decrement are one atomic statement (D-06).
    if (!events.tryReserveSeats(eventId, tickets, now)) {
        throw rejectionFor(eventId, tickets, now);   // decides 404 / EVENT_ALREADY_STARTED / INSUFFICIENT_SEATS
    }
    BigDecimal unitPrice = events.priceOf(eventId);
    return bookings.insertConfirmed(userId, eventId, tickets, unitPrice, unitPrice.multiply(BigDecimal.valueOf(tickets)), now);
}
```

## 10. Testing strategy

See `docs/decisions.md` D-11:
- Unit tests (`*Test`, run by Surefire), including a Mockito test of each service rule.
- HTTP and integration tests (`*IT`, run by Failsafe). One JaCoCo report and one HTML test report cover both.
- Testcontainers PostgreSQL for the SQL, constraints, full flows and the concurrency tests (B7, B13).
- Vitest and RTL for the SPA.
- Playwright end-to-end tests are cuttable.
- Coverage target: at least 85% backend line coverage; the build fails below 80%.

## 11. Boundaries

- **Always:** write the failing test first, and run the suite before each commit. Follow the commit format in `CLAUDE.md`. Validate every input at the API. Take "now" from the injected `Clock`.
- **Ask first (record in decisions.md):** adding a dependency not listed in §2, changing a rule in §4, changing an existing migration (add a new one instead).
- **Never:** commit secrets, `.local/` or `settings.local.json`. Rewrite pushed history. Edit transcripts in `prompts/` beyond redaction. Use floating point for money. Use H2 or other in-memory databases.

## 12. Out of scope (deferred)

- Refresh tokens and logout-everywhere: a 60-minute token is enough for a demo.
- Admin listing of all bookings, admin cancelling for users, refunds: not in the brief.
- Reducing seats, a "cancel event" flow: not in the brief. Delete is refused while bookings exist.
- `GET /api/events/{id}`: the UI works from list and search data.
- Multi-currency, payments, email notifications, seat maps.
- Rate limiting and account lockout.

## 13. Open questions

None blocking. Every gap was decided in `docs/decisions.md` D-12, and the instructions allow the agent to decide.

# Implementation Plan: Event Ticket Booking System

Source spec: `SPEC.md` (rule ids such as **B7**). Decisions: `docs/decisions.md` (**D-xx**). The task list lives in this file.
Deadline: **13 Dec 2026, 22:00 IST**. Budget: about 13 focused hours.

## Status (end of Phase 2, 12 Dec 2026)

- **M0–M3 done**: every A, E, B and X rule has passing unit and/or integration tests. `./mvnw clean verify`: 33 unit, 138 integration tests; line coverage 99.2%, branch 88.3%.
- **Nothing cut.** Transcripts: the developer adds every one at the end of the project; T0.1 and T5.4 are no longer agent tasks (D-16).
- **Deviation:** T3.5's check that cancelled bookings stay in My Bookings moved to T3.6, which builds that endpoint. The seat cap is migration V4 and the soft delete V5 (D-17).
- **Next:** M4 (frontend), then M5.

## Status (end of Phase 3, 12 Dec 2026)

- **M4 done**, all of T4.1–T4.9: register and login, the events dashboard with paging, search and filters, booking with an Admit-N picker and an exact total, My Bookings with cancel, and admin create, edit, delete and add seats.
- Frontend: 80 Vitest tests, about 98.7% line coverage; `tsc -b` and the build are clean.
- The Playwright walkthrough (T5.1, built early) passes against the running app, with every screen at 360, 768 and 1280 px.
- Backend unchanged: 33 unit and 138 integration tests.
- Nothing cut.
- **Next (Phase 4):** README with screenshots and My AI Usage, the test report snapshot, the optional deploy.

## Status (end of Phase 4, 13 Dec 2026)

- **M5 done:**
  - T5.1 Playwright: CI runs the walkthrough on a fresh database and fails on any skip;
  - T5.2 test report: `docs/test-report/`;
  - T5.3 README;
  - T5.5 deploy: Vercel Services with a container API and Neon, live at https://event-booking-ashy-six.vercel.app (D-22).
- **T5.4 transcripts:** left to the developer (D-16).
- **CI:** GitHub Actions, with three parallel jobs: backend, frontend and end to end.
- **Nothing cut.**

## Status (end of Phase 5, 13 Dec 2026, before the merge)

- **UI revamp on branch `ui-revamp`** (D-23), UI only: category colours and notched ticket cards; a modal ticket after booking that flies into a header wallet with a live count; My Bookings as a wallet with VOID stamps; skeletons, an entrance stagger, a ticket-shaped empty state and a perforated header.
- Frontend: 101 Vitest tests in 19 files, 98.59% lines; the walkthrough passes 4/4 on a fresh database. Backend unchanged.
- **Nothing cut** from the planned slices; the items the brief excluded were not built.

## Overview

Build the API first, as thin vertical slices. The first milestone (M1) makes **register → log in → admin creates event → list → book** work end to end through HTTP against real PostgreSQL. Later milestones harden the rules and add the remaining endpoints. Then the SPA repeats the same walking skeleton first, before search, bookings, admin edit and polish. Delivery work (report, README, transcripts, optional deploy) comes last.

Assumed phase mapping (D-14):

| Phase | Covers | Budget |
|---|---|---|
| Phase 2 | M0–M3, backend | ≈ 7 h |
| Phase 3 | M4, frontend | ≈ 4 h |
| Phase 4 | M5, end-to-end tests, docs, deploy | ≈ 2 h |

## How every task is done (the definition of done)

1. Write the named test. Run it, and **see it fail for the expected reason**: an assertion or a 404, not a compile error. A compile error is acceptable only when the test exists to force a new type into being; then add the empty type and re-run to get a real failure. Commit `test: …`.
2. Write the least code that passes. Run the whole backend suite (`./mvnw verify`). Commit `feat: …`.
3. Refactor only if it helps, keeping the suite green. Commit `refactor: …`.
4. Write each commit message to a file and run `git commit -F`, with the trailer after two blank lines (`CLAUDE.md`). Push after each green step.
5. Scaffolding and configuration with no behaviour use `chore:`. Documentation uses `docs:`. Neither needs a failing test.

6. **Every business rule added to a service also gets a Mockito unit test** (`*ServiceTest`) as well as the HTTP test (`*IT`). The unit test pins the rule; the IT pins the contract and the SQL.

**Honest red, never a fake one.** Code is written only as far as the current test demands:
- T1.8 books with a naive read-then-write decrement.
- The ticket-limit tests (T2.4) then drive a check in Java.
- The concurrent-booking test (T2.6) must **fail against that read-then-write code** before the conditional UPDATE exists.
- Cancellation follows the same pattern: T3.7 is naive, and T3.8 drives the conditional UPDATE.

If a race test passes by luck, run it again (more threads or repetitions) until the failure shows. Never commit a red that was not observed.

A guard test that passes on first run because an earlier task already made it true (e.g. T1.9's smoke flow) is committed as `test:` with a body that says so. It is never presented as red.

Size key: XS = 1 file, S = 1–2 files, M = 3–5 files. **[CUT]** marks a task that may be dropped if time runs short. Nothing the brief requires is marked [CUT].

## Dependency graph

```
M0 scaffold + test infra
 └─ T1.1 users schema ─ T1.2 register ─ T1.3 login ─ T1.4 security errors ─ T1.5 admin bootstrap
     └─ T1.6 events schema + create ─ T1.7 list upcoming
         └─ T1.8 bookings schema + book ─ T1.9 smoke flow        ← end-to-end API milestone
             ├─ M2 hardening (errors, validation, clock, concurrency)
             └─ M3 search, update, add-seats, delete, my bookings, cancel
                 └─ M4 SPA (auth → list → admin create → book → search → my bookings → admin edit → polish)
                     └─ M5 report, README, transcripts, deploy
```

---

## M0 Setup (≈ 45 min)

**T0.1 Copy the previous phase's transcript into `prompts/`** (XS). **Superseded:** the developer adds all transcripts at the end; no agent session touches them (D-16). Kept below as the record of the original plan.
- Copy the **previous** session's raw files (`<session-id>.jsonl` + `<session-id>/subagents/`) into `prompts/phase-N-…/`. A session only ever copies another, finished session, never its own.
- Redact (`[REDACTED]`) only credentials and secrets, personal email addresses, and local paths that reveal the Windows user name. Use a script that edits matches in place without printing them.
- Covers D3. Commit `docs:`.
- Done when: every line still parses as JSON, line counts match the originals, and a search finds no remaining personal email or secret.
- *Phases 1 and 2 ran in one session (`f8a40809`), so its transcript is copied at the start of Phase 3 from a new session (see prompts/README.md).*

**T0.2 Scaffold the backend** (M)
- Use Spring Initializr with Boot 4.2.x, Java 21, Maven, group `com.incubyte.eventbooking`. If 4.2 blocks for more than 30 minutes, fall back to 4.1.x and record why.
- Dependencies: web, security, oauth2-resource-server, validation, jdbc, flyway (+ `flyway-database-postgresql`), postgresql, testcontainers (postgresql, junit-jupiter).
- Plugins:
  - **Surefire** runs `*Test` and **Failsafe** runs `*IT`.
  - **JaCoCo** writes one execution file for both test kinds, then a single report.
  - The **surefire-report** HTML report reads both `surefire-reports` and `failsafe-reports`.
- `server.port=${PORT:8080}` (X8).
- `compose.yaml` with a local PostgreSQL whose password comes from `${POSTGRES_PASSWORD}` (no real password committed).
- `.env.example` with placeholders only: `SPRING_DATASOURCE_URL/USERNAME/PASSWORD`, `POSTGRES_PASSWORD`, `JWT_SECRET`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `ADMIN_NAME`, `FRONTEND_ORIGINS`, `PORT`.
- Remove `backend/.gitkeep`. Commit `chore:`.
- Done when:
  - `./mvnw verify` is green;
  - the output shows **one trivial unit test (Surefire) and one trivial IT (Failsafe, Testcontainers) both ran**;
  - `git ls-files --eol backend/mvnw` shows `i/lf`;
  - no secret is committed.

**T0.3 Test infrastructure** (S)
- A shared `@TestConfiguration` with `PostgreSQLContainer` + `@ServiceConnection`.
- A `MutableClock` test bean and a `Clock` bean in production config.
- Covers X3. Commit `chore:` / `test:`.
- Done when: an IT can set the clock to a given instant, and the context starts once per suite (container reused).

## M1 Walking skeleton: end to end over HTTP (≈ 2.5 h)

**T1.1 Users table** (S). Covers A3, A5 (constraints).
- Test first: `UserRepositoryIT.savesAndFindsByEmail` + `rejectsDuplicateEmail`. These fail because there is no table or repository.
- Build: `V1__users.sql`, `UserRepository` (JdbcClient).
- Done when: both tests are green, and the unique and lower-case constraints exist.

**T1.2 Register** (M). Covers A1, A2, A5.
- Test first: `AuthApiIT.registerReturns201WithTokenAndUserRole`. It sends `"role":"ADMIN"` and expects `USER`, with a hash starting `$2`. It fails with 404 (no endpoint).
- Build: `AuthController`, `AuthService`, `PasswordEncoder` bean, `TokenService` (NimbusJwtEncoder HS256).
- Done when: green, and the response holds no password or hash.

**T1.3 Log in** (S). Covers A6, A7.
- Test first: `AuthApiIT.loginWithCorrectPasswordReturnsToken`, `loginWithWrongPasswordOrUnknownEmailReturns401InvalidCredentials`, and `TokenServiceTest.tokenHasSubRoleAndExpiryOf60Minutes` (fixed clock).
- Done when: all green, and the token decodes with the expected claims.

**T1.4 Security errors as Problem Details** (S). Covers A8, A9, X1 (security part).
- Test first: `SecurityIT`:
  - no, garbage, wrong-signature or expired token → 401 `UNAUTHENTICATED`, problem+json;
  - USER on `POST /api/events` → 403 `FORBIDDEN`.
- Build: `JwtDecoder` bean (`withSecretKey`, HS256), role-claim converter, entry point, access-denied handler.
- Done when: green.

**T1.5 Admin bootstrap** (S). Covers A10, A2.
- Test first: `AdminBootstrapIT`:
  - with env set, an ADMIN is created once;
  - an existing email is left unchanged;
  - with env unset, nothing is created;
  - **a second bootstrap racing the first (simulated by inserting the same email first) does not fail startup**, thanks to `ON CONFLICT DO NOTHING`.
- Done when: green, and no admin password appears in any committed file.

**T1.6 Events table and create** (M). Covers E1, E14 (schema).
- Test first: `EventApiIT.adminCreatesEventReturns201WithLocation`. It fails with 404.
- Build: `V2__events.sql`, `EventController.create`, `EventService`, `EventRepository`.
- Done when: green, and the event is stored with UTC `starts_at` and `NUMERIC` price.

**T1.7 List upcoming events** (S). Covers E4 (filter and sort).
- Test first: `EventApiIT.listReturnsOnlyUpcomingSortedByStart`. The clock is set between a past and two future events.
- Done when: green, and the list is ordered by start time.

**T1.8 Bookings table and book** (M). Covers B1, B5, B6.
- Test first: `BookingApiIT.userBooksTwoTicketsSeatsDecreaseAndBookingStored`. It checks `unitPrice`, `totalPrice`, `bookedAt` = the clock, and `CONFIRMED`. It fails with 404.
- Also `BookingServiceTest.totalIsUnitPriceTimesTickets` (Mockito).
- Build: `V3__bookings.sql`, `BookingController`, `BookingService`, `BookingRepository`. Booking uses the **simplest decrement**: read the event, write `seats - tickets`, insert the booking, all in one `@Transactional`. No limit check yet: no test demands it.
- Done when: green.

**T1.9 Smoke flow** (XS). Covers A1, A6, E1, E4, B1.
- `SmokeFlowIT`: register → login → admin login → create → list → book → list shows reduced seats.
- It guards the slice already built, so it passes at once. Commit it as `test:` with a body saying it is a guard test, not a red step.
- Done when: green. **Milestone: the core flow works end to end over HTTP.**

### Checkpoint M1
- [ ] `./mvnw verify` is green. The history shows test → feat pairs. Everything is pushed.

## M2 Hardening the rules (≈ 2 h)

**T2.1 Global error handler** (M). Covers X1, X2, X5, X9.
- Test first: `ErrorHandlingIT`:
  - malformed JSON → 400 `MALFORMED_REQUEST`;
  - an unknown route → 404 `NOT_FOUND`;
  - `DELETE /api/auth/login` → 405 `METHOD_NOT_ALLOWED`;
  - a `text/plain` body → 415 `UNSUPPORTED_MEDIA_TYPE`;
  - a forced runtime exception → 500 `INTERNAL_ERROR` with no stack trace.
- Plus `@WebMvcTest` for the `errors[]` field-list shape.
- Done when: green.

**T2.2 Auth validation and duplicate email** (S). Covers A3, A4.
- Test first: `AuthValidationIT`:
  - a blank name, a bad email, 7-character and 73-character passwords → 400 with field errors;
  - `Asha@Example.com` after `asha@example.com` → 409 `EMAIL_ALREADY_REGISTERED`.
- Also `AuthServiceTest.duplicateEmailIsRejected` (Mockito).
- Done when: green.

**T2.3 Event validation, code normalisation and duplicate code** (M). Covers E2, E3.
- Test first: `EventValidationIT`. It is parameterised over each bad field: a past `startsAt`, a date without an offset, 3 decimal places in the price, an unknown category, a bad code.
- `EventApiIT.duplicateCodeCaseInsensitiveReturns409`.
- A unique violation from the database is mapped to 409.
- Done when: green.

**T2.4 Ticket count validation** (S). Covers B2, B3.
- Test first: `BookingValidationIT`, parameterised:
  - `0`, `-1`, missing → `VALIDATION_FAILED`;
  - `2.5`, `"2"`, `true` → `MALFORMED_REQUEST`;
  - more than the seats left, or a sold-out event → 409 `INSUFFICIENT_SEATS`;
  - in every case the seats are unchanged and there are 0 bookings.
- Also `BookingServiceTest.moreTicketsThanSeatsIsRejected` (Mockito).
- This drives a **read-then-check in Java** (still not atomic).
- Watch for: Jackson coerces `2.5` and `"2"` to int by default. Disable float-to-int and scalar coercion.
- Done when: green.

**T2.5 No booking after the start** (XS). Covers B4, X3.
- Test first: `BookingApiIT.bookingAtOrAfterStartReturns409EventAlreadyStarted`. The clock is moved to exactly `startsAt`, then past it.
- Also `BookingServiceTest.startedEventIsRejected`.
- Done when: green, and the seats are unchanged.

**T2.6 Concurrency: last seats** (S). Covers B7, B6.
- Test first: `BookingConcurrencyIT`. 20 threads, released together by a `CountDownLatch`, each book 1 ticket for a 5-seat event. Assert:
  - exactly 5 `201` responses and 15 `INSUFFICIENT_SEATS`;
  - `seats_available` = 0;
  - the sum of booked tickets = 5.
- It **must fail against the read-then-check code** from T2.4 (lost updates oversell). If it passes by luck, repeat it, or raise the thread count, until the failure shows. Commit `test:` only after seeing it fail.
- Then `feat:` the conditional atomic UPDATE (D-06). The T2.4 and T2.5 tests keep passing because the 0-row case is diagnosed into the same errors.
- Done when: green across 5 repeated runs (`@RepeatedTest(5)`).

### Checkpoint M2
- [ ] All A, B1–B7 and E1–E4 rules have green tests. JaCoCo line coverage is at least 80%.

## M3 Remaining endpoints (≈ 2.5 h)

**T3.1 Search** (M). Covers E5, E6.
- Test first: `EventSearchIT`, with one test per filter and one combining all of them. Also:
  - `%` in `name` is matched literally;
  - `from>to` and `minPrice>maxPrice` → 400.
- Done when: green.

**T3.2 Pagination** (S) **[CUT]**. Covers E4 (paging).
- Test first: `EventApiIT.pagesAreStableAndSizeCapped`. `size=101` → 400.
- If cut: return all upcoming events, sorted, and first change E4 in SPEC.md and D-12.

**T3.3 Update an event** (M). Covers E7, E8, E9, E10.
- Test first: `EventUpdateIT`:
  - updating the fields works, and a `seatsAvailable` in the body is ignored;
  - another live event's code → 409, while keeping its own code is fine;
  - an unknown or deleted id → 404;
  - after a price change, existing bookings keep their old price;
  - for an event that has started: an **unchanged** `startsAt` is accepted, a **changed** past `startsAt` → 400.
- Also `EventServiceTest.changedStartMustBeInFutureButUnchangedStartIsAllowed` (Mockito).
- Done when: green.

**T3.4 Add seats** (S). Covers E13, E14, E9.
- Test first: `AddSeatsIT`:
  - +50 increases the seats by exactly 50;
  - `0`, `-5`, `1000001`, `2.5` → 400 and the seats are unchanged;
  - adding past the 1,000,000 cap (seats + confirmed tickets) → 409 `SEAT_LIMIT_EXCEEDED`;
  - USER → 403;
  - an unknown id → 404.
- Also `EventServiceTest.addSeatsPastCapIsRejected`.
- Done when: green.

**T3.5 Delete an event (soft)** (S). Covers E11, E12, E9, E3, B8.
- Test first: `EventDeleteIT`:
  - no bookings → 204, and the event is gone from list and search;
  - `PUT`, `add-seats`, `book` and `DELETE` on it → 404;
  - only cancelled bookings → 204, and the owner still sees them in My Bookings;
  - its code can be reused by a new event;
  - a confirmed booking exists → 409 `EVENT_HAS_BOOKINGS` and the event is still listed.
- Also `EventServiceTest.deleteWithConfirmedBookingsIsRefused`.
- Build: `V4__soft_delete_events.sql` (adds `deleted_at`, swaps the unique constraint for the partial unique index), then `SELECT … FOR UPDATE`, count, set `deleted_at` (D-06).
- Done when: green.

**T3.6 My bookings** (S). Covers B8.
- Test first: `MyBookingsIT`. Two users with bookings: each sees only their own, newest first, with an event summary, including cancelled ones.
- Done when: green.

**T3.7 Cancel a booking** (M). Covers B9, B10, B11, B12, B14.
- Test first: `CancelBookingIT`:
  - the owner cancels → 200, `CANCELLED`, `cancelledAt` set, seats restored;
  - another user or an admin → 403;
  - cancelling twice → 409;
  - after the start (clock moved) → 409 `EVENT_ALREADY_STARTED`;
  - an unknown id → 404.
- Also `BookingServiceTest` cases for owner, already-cancelled and started.
- Build: the **naive** version: read the booking, check in Java, write the status, add the seats back.
- Done when: green.

**T3.8 Concurrency: double cancel** (S). Covers B13.
- Test first: `CancelConcurrencyIT`. Several threads cancel the same booking together. Assert exactly one 200, the rest 409 `BOOKING_ALREADY_CANCELLED`, and the seats restored exactly once.
- It **must fail against the naive cancel from T3.7** (seats returned more than once). Repeat until the failure is observed.
- Then `feat:` the conditional `UPDATE … WHERE status='CONFIRMED'`.
- Done when: green across `@RepeatedTest(5)`.

**T3.9 CORS for the configured origins** (XS) **[CUT]**. Covers X6.
- Test first: `CorsIT`. A preflight from `http://localhost:5173` is allowed; one from `http://evil.test` is refused.
- This is only needed if the API is deployed on a different origin from the SPA. Local development uses the Vite proxy. If cut, first move X6 to "Out of scope" in SPEC.md.

**T3.10 Backend test report and coverage** (XS). Covers D2, X7.
- The reports are already wired in T0.2. Add a JaCoCo `check` at 80% lines (the check itself is **[CUT]**-able, the report is not).
- Commit `chore:`.
- Done when: `./mvnw verify` produces one HTML test report covering unit **and** integration tests, and `target/site/jacoco/index.html` covering both. Coverage is at least 85%.

### Checkpoint M3, end of Phase 2
- [ ] Every A, E, B and X rule has a passing test, and the suite is green.
- [ ] A manual curl run of the whole flow works.
- [ ] Coverage is at least 85%.
- [ ] Pushed.

## M4 Frontend (≈ 4 h)

The same walking skeleton comes first (T4.1–T4.5), then the rest. Tests use Vitest + RTL with a mocked `fetch`/API client. Commits keep the test → feat rhythm for logic and components.

**T4.1 Scaffold** (M). Covers U8 (base).
- Vite React-TS, Tailwind CSS, React Router, Vitest + RTL + coverage-v8.
- Vite dev proxy `/api` → `:8080`.
- `api/client.ts`, which adds the Bearer token and turns problem+json into a typed error.
- Test first: `client.test.ts`: it attaches the token, and a 401 clears the token and calls `onUnauthorized`.
- Done when: `npm test` and `npm run build` are green.

**T4.2 Register and log in** (M). Covers U1, U2.
- Test first: `LoginPage.test.tsx` and `RegisterPage.test.tsx`:
  - client validation messages;
  - a server field error is shown next to its field;
  - success stores the token and navigates to `/`.
- `ProtectedRoute.test.tsx`: no token → redirect to `/login`.
- Done when: green.

**T4.3 Upcoming events dashboard** (S). Covers U3.
- Test first: `EventsPage.test.tsx`. It renders cards with name, code, venue, category, local time, ₹ price and seats left, and shows loading and empty states.
- Done when: green.

**T4.4 Admin: create event** (S). Covers U7 (create).
- Test first: `EventForm.test.tsx`:
  - validation;
  - it submits an ISO-8601 time with an offset;
  - 409 `EVENT_CODE_TAKEN` is shown on the code field;
  - it is hidden for the USER role.
- Done when: green.

**T4.5 Book tickets** (M). Covers U5.
- Test first: `BookButton.test.tsx`:
  - it is disabled with "Sold out" when seats are 0;
  - it is disabled with "Started" when `startsAt` ≤ now (fake timers);
  - the quantity is limited to 1 to `seatsAvailable`, and the total is shown;
  - success updates the seats;
  - 409 is shown.
- Done when: green. **Milestone: register, log in, create, list and book work in the browser.** Check manually against the running API.

**T4.6 Search and filters** (S). Covers U4.
- Test first: `SearchPanel.test.tsx`. It builds the query string from the filled fields only, shows an empty state, and prevents from > to.
- Done when: green.

**T4.7 My Bookings and cancel** (S). Covers U6.
- Test first: `MyBookingsPage.test.tsx`:
  - Cancel is shown only for `CONFIRMED` bookings whose event has not started;
  - cancelling updates the status;
  - errors are shown.
- Done when: green.

**T4.8 Admin: edit, delete and add seats** (M). Covers U7.
- Test first: `AdminActions.test.tsx`:
  - the edit form is pre-filled and has no seats field;
  - delete asks for confirmation and shows 409 `EVENT_HAS_BOOKINGS`;
  - add-seats validates a whole number from 1 to 1,000,000, and shows 409 `SEAT_LIMIT_EXCEEDED` when seats + booked tickets would pass the 1,000,000 cap (E13).
- Done when: green.

**T4.9 Design, responsiveness and accessibility** (M).
- Apply the visual design (ui-ux-pro-max / Impeccable in Phase 3).
- Check at 360, 768 and 1280 px. Labels, focus rings and contrast.
- Test first: an axe-style check or RTL role queries on the main pages. Covers U8.
- Animations and dark mode are **[CUT]**.
- Done when: a manual check at the three widths passes, with no axe violations on the main pages.

### Checkpoint M4, end of Phase 3
- [ ] `npm test` and `npm run build` are green, and the frontend coverage report is generated.
- [ ] The whole flow works manually against the local API, for both the user and admin roles.

## M5 Delivery (≈ 2 h)

**T5.1 Playwright end-to-end test** (M) **[CUT]**. Covers U1–U7.
- `e2e/booking.spec.ts`: register → admin creates event → user books → sees the booking → cancels → seats restored.
- Done when: green locally.

**T5.2 Test report snapshot** (S). Covers D2.
- Copy the Surefire HTML summary, the JaCoCo `index.html` (+ CSV) and the Vitest summary into `docs/test-report/`, with screenshots for the README.
- Done when: the README links open.

**T5.3 README** (M). Covers D1.
- Contents:
  - the project explanation;
  - the stack and why (link to the decisions);
  - setup for the backend (Docker, env vars, `./mvnw spring-boot:run`) and the frontend;
  - how to run the tests;
  - screenshots (in `docs/screenshots/`);
  - the API summary;
  - the **My AI Usage** section: tools, how they were used, reflection.
- Done when: a fresh clone following the README runs both apps and the tests.

**T5.4 Final transcripts** (XS). Covers D3. **Done by the developer** after the last session ends, including the separate session that rewrote the trailers (D-16, D-18).
- Copy every remaining session's transcript (Phases 2–4) as in T0.1.
- The last session copies itself after it ends, as a final `docs:` commit made by hand.
- Done when: the `prompts/README.md` index lists every session.

**T5.5 Deploy** (M) **[CUT]**. Covers D5.
- Create a Neon project in `aws-ap-southeast-1` (Flyway runs on startup).
- Deploy the API on Vercel Services with a container (timebox 45 min), falling back to Render free (D-13).
- Deploy the SPA on Vercel with the SPA rewrite. ~~and `VITE_API_BASE_URL`~~ (corrected: the client calls relative `/api` paths, D-13, D-22).
- Done when: the live URL passes the smoke flow manually, and the link is in the README.

**T5.6 Final traceability and submit** (XS).
- Re-check the table below and confirm a green suite on a clean clone.
- Confirm `git log` shows the trailer on every AI-assisted commit and that the repository is public. Every commit ends with `Co-authored-by: Claude <noreply@anthropic.com>`. The earlier `AI@users.noreply.github.com` trailers were corrected in one history rewrite on 12 Dec 2026, because GitHub credited that address to an unrelated user named `AI` (D-18).
- Done when: the repository link is submitted before 22:00 IST.

### Checkpoint M5
- [ ] Every brief requirement in the table is ✅. Submitted.

---

## Cut list (in order of what goes first)

T5.1 Playwright → T5.5 deploy → T3.9 CORS (only needed when deploying) → T3.2 pagination → the JaCoCo threshold gate in T3.10 (the report stays) → animations and dark mode in T4.9.
None of these is required by the brief.

## Risks and mitigations

| Risk | Impact | Mitigation |
|---|---|---|
| OneDrive locks files during `npm install` or Maven builds, or syncs `.git` | High | Pause OneDrive for 24 h and keep the folder on this device (D-04). |
| Docker Desktop not running, so Testcontainers fails | High | Start Docker Desktop before Phase 2. A Neon test branch is the fallback (D-11). |
| Spring Boot 4 / Security 7 / Jackson 3 APIs differ from older tutorials | Med | Check the official docs for each API at the time of use. The HS256 decoder setup is marked unverified in D-05. |
| Jackson coerces `2.5` or `"2"` into `tickets` | Med | T2.4 tests it explicitly. Disable the coercions. |
| Time runs out | High | Vertical slices mean every checkpoint is shippable. Follow the cut list. |
| Concurrency tests are flaky | Med | Release threads together with a latch, assert totals rather than ordering, `@RepeatedTest(5)`. |
| Vercel container runtime is beta | Low | Deployment is optional and timeboxed, with Render as the fallback. |

## Traceability: brief → SPEC → PLAN

| # | Brief requirement | SPEC rule(s) | PLAN task(s) |
|---|---|---|---|
| 1 | RESTful backend (Java, per Incubyte's exception) | §2, §3, D-01 | T0.2 |
| 2 | Connects to a real database, not in-memory | §6, X7 | T0.2, T0.3, T1.1 |
| 3 | Users can register and log in | A1, A3, A4, A6 | T1.2, T1.3, T2.2 |
| 4 | Token-based (JWT) auth secures endpoints | A7, A8, A9 | T1.3, T1.4 |
| 5 | `POST /api/auth/register`, `POST /api/auth/login` | A1–A6 | T1.2, T1.3, T2.2 |
| 6 | `POST /api/events` (admin only) | E1, E2, A9 | T1.6, T2.3, T1.4 |
| 7 | `GET /api/events`: all upcoming events | E4 | T1.7, T3.2 |
| 8 | `GET /api/events/search` by name, venue, category, date range, price range | E5, E6 | T3.1 |
| 9 | `PUT /api/events/:id` (admin only) | E7, E8, E9, E10 | T3.3 |
| 10 | `DELETE /api/events/:id` (admin only) | E11, E12, E9 (soft delete) | T3.5 |
| 11 | Events endpoints are protected | A8, A9 | T1.4 |
| 12 | `POST /api/events/:id/book` `{tickets}`; seats decrease by that amount | B1, B5, B6 | T1.8 |
| 13 | `POST /api/events/:id/add-seats` `{seats}` (admin only) | E13 | T3.4 |
| 14 | `GET /api/bookings/me` | B8 | T3.6 |
| 15 | `POST /api/bookings/:id/cancel` (only the user who made it) | B9, B10, B14 | T3.7 |
| 16 | Event fields: unique id, code, name, venue, category, date and time, price, seats | §6, E2 | T1.6, T2.3 |
| 17 | Unique event code on add **and** update, with a clear error | E3, E8, X1 | T2.3, T3.3 |
| 18 | Tickets a whole number ≥ 1 and ≤ seats; clear error; seats unchanged | B2, B3, X1, X2 | T2.4 |
| 19 | No booking for events that have started | B4, X3 | T2.5 |
| 20 | Booking record: user, event, tickets, total = price at booking × tickets, time, status | B5, X4 | T1.8 |
| 21 | Cancel: owner only, before start, marks cancelled, returns seats, never twice | B9–B13 | T3.7, T3.8 |
| 22 | (Implied by correctness) no overselling under concurrent bookings | B7 | T2.6 |
| 23 | SPA with HTML5, CSS3, Tailwind, React | §2, U8 | T4.1 |
| 24 | Registration and login forms | U1, U2 | T4.2 |
| 25 | Dashboard of upcoming events | U3 | T4.3 |
| 26 | Search and filter events | U4 | T4.6 |
| 27 | Book button with a quantity choice; disabled when sold out or started | U5 | T4.5 |
| 28 | My Bookings page with Cancel on bookings that can still be cancelled | U6 | T4.7 |
| 29 | Admin UI: add, update and delete events, add seats | U7 | T4.4, T4.8 |
| 30 | Visually appealing, responsive, great UX | U8 | T4.9 |
| 31 | TDD with a visible red-green-refactor history; high, meaningful coverage | D4, §10 | every task (definition of done), T3.10 |
| 32 | Clean code, SOLID, meaningful comments and names | §9, CLAUDE.md rules 4–5 | every task's refactor step |
| 33 | Frequent, descriptive commits | D4 | every task |
| 34 | AI co-author trailer after two blank lines on AI-assisted commits | D4 | every commit (CLAUDE.md rule 3); rehearsed in Phase 1 |
| 35 | README: explanation, local setup (backend and frontend), screenshots | D1 | T5.3 |
| 36 | README "My AI Usage": tools, how they were used, reflection | D1 | T5.3 |
| 37 | Test report showing the suite's results | D2 | T3.10, T5.2 |
| 38 | `prompts/` with every session, raw (redactions only) | D3 | T0.1 (each phase), T5.4 |
| 39 | (Optional) deployed live app | D5 | T5.5 [CUT] |
| 40 | Fresh repository, first commit dated after receiving the brief | none | Phase 1 commit (12 Dec 2026) |
| 41 | Public GitHub repository link (or bundle) | none | T5.6 |
| 42 | No plagiarism | none | All code written in this repository through the TDD tasks; no copied repositories |

Every row has at least one SPEC rule (or a process item) and at least one task. No required row depends only on a [CUT] task: row 7's [CUT] T3.2 only adds pagination, and T1.7 covers the requirement.

# Test report

A snapshot taken on 13 Dec 2026. The frontend figures come from the Phase 5 branch `ui-revamp` at commit `2c6fc52`; the backend has not changed since commit `e39e830`, where its figures were taken. CI runs the same suites on every push: see the [Actions tab](https://github.com/tanaysinghh/event-booking/actions/workflows/ci.yml), where each run uploads these reports as artifacts.

| Suite | Tool | Tests | Result | Coverage |
|---|---|---|---|---|
| Backend unit (`*Test`) | JUnit Jupiter 6, Mockito, AssertJ (Surefire) | 33 | 33 passed, 0 skipped | combined with integration below |
| Backend integration (`*IT`) | Spring Boot test, Testcontainers PostgreSQL 17 (Failsafe) | 138 | 138 passed, 0 skipped | **lines 99.2%** (504/508), branches 88.3% (106/120), instructions 99.1% |
| Frontend unit and component | Vitest 5, React Testing Library, jsdom | 101 in 19 files | 101 passed, 0 skipped | **lines 98.59%** (490/497), statements 97.36%, branches 92.89%, functions 96.06% |
| End to end | Playwright 1.66, Chromium, against the running app on an empty database | 4 | 4 passed, 0 skipped | n/a |
| Live smoke check | Playwright against the deployed demo | 2 | 2 passed | n/a |

The JaCoCo `check` fails the build below 80% line coverage. The backend total is one report built from both runners.

## Open the HTML reports

GitHub shows HTML files as source, so clone the repository and open them in a browser:

| Report | File |
|---|---|
| Backend tests, unit and integration in one page | [`backend/tests/surefire.html`](backend/tests/surefire.html) |
| Backend coverage (JaCoCo) | [`backend/coverage/index.html`](backend/coverage/index.html), also [`jacoco.csv`](backend/coverage/jacoco.csv) |
| Frontend coverage (V8) | [`frontend/coverage/index.html`](frontend/coverage/index.html), also [`coverage-summary.json`](frontend/coverage/coverage-summary.json) |

## What each suite covers

- **Backend unit tests** pin each service rule with mocked repositories: price arithmetic, which error a failed booking gets, the clock decisions, the admin bootstrap, and JWT contents and expiry.
- **Backend integration tests** run the real HTTP API against real PostgreSQL. They cover every rule in `SPEC.md` §4 (A, E, B and X), the error shape, the database constraints, and two race tests:
  - `BookingConcurrencyIT`: 20 threads book the last 5 seats, and exactly 5 succeed.
  - `CancelConcurrencyIT`: parallel cancels of one booking return the seats exactly once.
  Both were seen to fail against the naive code before the conditional UPDATEs were written (see the `test:` commits).
- **Frontend tests**, by file:

  | File | Tests | | File | Tests |
  |---|---|---|---|---|
  | `auth/auth.test.tsx` | 13 | | `lib/bookingRules.test.ts` | 5 |
  | `admin/AdminActions.test.tsx` | 11 | | `events/EventsPage.test.tsx` | 4 |
  | `api/client.test.ts` | 10 | | `events/Search.test.tsx` | 4 |
  | `bookings/MyBookingsPage.test.tsx` | 8 | | `lib/money.test.ts` | 4 |
  | `events/TicketDialog.test.tsx` | 7 | | `events/Polish.test.tsx` | 3 |
  | `lib/time.test.ts` | 7 | | `events/TicketCard.test.tsx` | 3 |
  | `events/BookTickets.test.tsx` | 6 | | `App.test.tsx` | 2 |
  | `wallet/Wallet.test.tsx` | 6 | | `components/ConfirmAction.test.tsx` | 1 |
  | `admin/NewEventPage.test.tsx` | 5 | | `components/LoadState.test.tsx` | 1 |
  | | | | `viteConfig.test.ts` | 1 |

- **End to end** (`frontend/e2e/walkthrough.spec.ts`):
  - **Walkthrough:** register; a wrong password; the admin creates four events; search; book two tickets, check the ticket that opens and close it with Add to wallet (focus back on Book, wallet count 1); sell out an event and close its ticket with Escape (count 2); My Bookings; cancel; edit; add seats; a refused delete and a successful one.
  - **Screenshots** are taken with animations run to their end state, so they show settled screens.
  - **Width checks:** every screen at 360, 768 and 1280 px, checking that nothing scrolls sideways.
  - **In CI:** the job fails if any test is skipped or none ran.
- **Live smoke check** (`frontend/e2e-live/live-check.spec.ts`): the same journeys against the deployed site, as a new user and as the demo admin, cleaning up after itself. It closes the ticket after booking.

## How to reproduce

```bash
cd backend && ./mvnw verify          # needs Docker; writes target/reports/surefire.html and target/site/jacoco/
cd frontend && npm ci && npm run coverage
# end to end: see frontend/e2e/README.md (needs the API, the web app and an empty database)
```

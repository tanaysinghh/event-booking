# Event Ticket Booking System

[![CI](https://github.com/tanaysinghh/event-booking/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/tanaysinghh/event-booking/actions/workflows/ci.yml)

A full-stack ticket booking app, built test-first for Incubyte's Software Craftsperson assessment. Users register, log in, browse and search upcoming events, book tickets and cancel their own bookings. Admins also create, edit and delete events and add seats.

- **API:** Java 21, Spring Boot 4.2, Spring Security (JWT), PostgreSQL 17, Flyway, plain SQL through `JdbcClient`
- **Web app:** React 19, TypeScript, Vite, Tailwind CSS v4, React Router
- **Tests:** JUnit 6, Mockito, Testcontainers, Vitest, React Testing Library, Playwright

**Live demo:** https://event-booking-ashy-six.vercel.app (see [Live demo](#live-demo) for the admin login and its limits)

**Why Java?** The brief lists Node.js, Python or Ruby for the backend. Incubyte allowed me to use any stack for this assessment, so I chose Java with Spring Boot, the stack I can explain line by line ([D-01](docs/decisions.md#d-01-backend-language-java-not-node-python-or-ruby)). Everything else in the brief still applies.

| Document | What it holds |
|---|---|
| [SPEC.md](SPEC.md) | Endpoints, numbered business rules (A1…, E1…, B1…), error codes, data model |
| [PLAN.md](PLAN.md) | Ordered TDD tasks and the brief → spec → plan traceability table |
| [docs/decisions.md](docs/decisions.md) | Every design decision, with the options considered and the reasons |
| [docs/test-report/](docs/test-report/README.md) | Test results and coverage for both apps |
| [CLAUDE.md](CLAUDE.md) | Working rules: TDD commits, commit format, no secrets |
| [prompts/](prompts/README.md) | Raw AI session transcripts |

## Screenshots

| Upcoming events (user) | Booking with a quantity picker | My Bookings |
|---|---|---|
| ![Events](docs/screenshots/events-user.png) | ![Book](docs/screenshots/book-picker.png) | ![My bookings](docs/screenshots/my-bookings-cancelled.png) |

| The ticket after booking | Admin: delete refused while bookings exist | Phone, 360 px |
|---|---|---|
| ![Ticket dialog](docs/screenshots/ticket-dialog.png) | ![Delete refused](docs/screenshots/admin-delete-refused.png) | ![360 px](docs/screenshots/360-events.png) |

Every screen at 360, 768 and 1280 px is in [docs/screenshots/](docs/screenshots/).

## How it works

- **Overselling is impossible.** A booking is one conditional `UPDATE … SET seats_available = seats_available - n WHERE … seats_available >= n AND starts_at > now`, plus the booking insert, in one transaction. A cancel only changes a `CONFIRMED` row. Two race tests (20 threads for the last 5 seats; parallel cancels of one booking) were seen to fail against naive code before this was written ([D-06](docs/decisions.md#d-06-preventing-overselling-and-double-cancellation)).
- **Money** is `NUMERIC`/`BigDecimal` in the API and integer paise in the browser; no floating point anywhere ([D-09](docs/decisions.md#d-09-money)).
- **Time:** the server's injected clock decides whether an event has started; times are stored and returned in UTC ([D-08](docs/decisions.md#d-08-time)).
- **Errors** are RFC 9457 Problem Details with a stable `code`, such as `INSUFFICIENT_SEATS` ([SPEC.md §5](SPEC.md#5-error-format-and-codes)).
- **Deleting an event** with confirmed bookings is refused (409). Otherwise it is a soft delete, so users keep their booking history ([D-12](docs/decisions.md#d-12-gaps-the-brief-leaves-open)).
- **Admins** are created only from environment variables at startup. Registration always creates a `USER` ([D-05](docs/decisions.md#d-05-authentication)).

### API

All under `/api`; JSON in and out. Everything except register and login needs `Authorization: Bearer <token>`.

| Endpoint | Who |
|---|---|
| `POST /auth/register`, `POST /auth/login` | anyone |
| `GET /events?page&size`, `GET /events/search?name&venue&category&from&to&minPrice&maxPrice` | any user |
| `POST /events`, `PUT /events/{id}`, `DELETE /events/{id}`, `POST /events/{id}/add-seats` | admin |
| `POST /events/{id}/book`, `GET /bookings/me`, `POST /bookings/{id}/cancel` | any user (cancel: the owner only) |

Full contract, rules and error codes: [SPEC.md](SPEC.md).

## Run it locally

**You need:** Java 21, Docker (for the database and the integration tests), Node.js 24 and Git. Maven comes with the project (`mvnw`).

```bash
git clone https://github.com/tanaysinghh/event-booking.git
cd event-booking
```

### 1. Configure the environment

Copy the template and replace every `change-me` with your own values. `backend/.env` is gitignored; never commit it.

```bash
cp backend/.env.example backend/.env
openssl rand -base64 48        # a value for JWT_SECRET (at least 32 bytes)
```

```powershell
Copy-Item backend\.env.example backend\.env
$b = New-Object byte[] 48; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)   # a value for JWT_SECRET
```

| Variable | Meaning |
|---|---|
| `POSTGRES_PASSWORD`, `POSTGRES_PORT` | Password and host port of the local database container. Use another port, such as 5433, if 5432 is taken, and change `SPRING_DATASOURCE_URL` to match. |
| `SPRING_DATASOURCE_URL`, `_USERNAME`, `_PASSWORD` | How the API reaches PostgreSQL. The password is the same as `POSTGRES_PASSWORD`. |
| `JWT_SECRET` | Signs login tokens. At least 32 bytes; the API refuses to start without it. |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `ADMIN_NAME` | The admin account created on first start. An existing account is never changed. |
| `FRONTEND_ORIGINS` | Origins allowed by CORS. Default `http://localhost:5173`. |
| `PORT` | The API's port. Default 8080. The web app's dev server expects 8080. |

### 2. Start the database and the API

bash (Linux, macOS, Git Bash):

```bash
docker compose --env-file backend/.env -f backend/compose.yaml up -d
cd backend
set -a && . ./.env && set +a          # export the variables into this shell
./mvnw spring-boot:run                # Flyway creates the tables on start
```

PowerShell:

```powershell
docker compose --env-file backend\.env -f backend\compose.yaml up -d
cd backend
Get-Content .env | Where-Object { $_ -match '^[A-Z_]+=' } | ForEach-Object { $k, $v = $_ -split '=', 2; Set-Item "env:$k" $v }
.\mvnw.cmd spring-boot:run
```

The API listens on http://localhost:8080. `GET /api/events` without a token answers 401, which shows it is up.

### 3. Start the web app

In a second terminal:

```bash
cd frontend
npm ci
npm run dev
```

Open http://localhost:5173. Vite forwards `/api` to the API on port 8080, so the browser only ever calls its own origin. Log in with the `ADMIN_EMAIL` and `ADMIN_PASSWORD` from your `.env` to see the admin screens, or register a normal user.

## Run the tests

| What | Command | Notes |
|---|---|---|
| Backend: unit and integration tests, coverage | `cd backend && ./mvnw verify` (PowerShell: `.\mvnw.cmd verify`) | Needs Docker running: Testcontainers starts its own PostgreSQL 17, so no `.env` is needed. Fails below 80% line coverage. Reports: `target/reports/surefire.html`, `target/site/jacoco/index.html`. |
| Frontend: tests with coverage | `cd frontend && npm run coverage` | Report: `frontend/coverage/index.html` |
| Frontend: types, lint, build | `npm run typecheck`, `npm run lint`, `npm run build` | |
| End to end (Playwright) | see [frontend/e2e/README.md](frontend/e2e/README.md) | Needs the API and web app running against an **empty** database. Run `npx playwright install chromium` once. |

Latest results (details in [docs/test-report/](docs/test-report/README.md)):

| Suite | Tests | Coverage |
|---|---|---|
| Backend unit | 33 passed | lines 99.2%, branches 88.3% (unit and integration combined) |
| Backend integration (real PostgreSQL) | 138 passed | |
| Frontend (Vitest + RTL) | 101 passed | lines 98.59%, branches 92.89% |
| End to end (Playwright) | 4 passed | |

CI ([.github/workflows/ci.yml](.github/workflows/ci.yml)) runs all of these on every push, in three parallel jobs, and fails if any Playwright test is skipped.

## Live demo

**https://event-booking-ashy-six.vercel.app**

One Vercel project with two services, both in Singapore (`sin1`): the built web app, and the API as a container. Requests to `/api/*` go to the API, everything else to the web app, so there is one origin and no cross-site calls. The database is Neon PostgreSQL 17 in `aws-ap-southeast-1` (Singapore). See [D-22](docs/decisions.md#d-22-deployment-ci-and-the-test-report-phase-4).

Register your own account to try booking, or use the demo admin:

| Email | Password |
|---|---|
| `demo-admin@example.com` | `BoxOffice-717038a4` |

> [!WARNING]
> **This admin login is public.** Anyone can use it, so anything you create with it can be changed or deleted by others. When you register, use a made-up email and **a password you use nowhere else**. The demo stores only what you type into it.

The demo is seeded with [scripts/seed-demo.mjs](scripts/seed-demo.mjs). A separate seed user, whose password is not published, holds one booking on most events, so the public admin cannot delete them. One event is sold out.

**Limits:**
- **Cold start:** the API container and the database both scale to zero when idle. The first request after 16 idle minutes took **about 9.5 s** (the database woke in another 0.5 s); after that, an API call takes about 0.25 s and a page about 0.16 s (measured from India on 13 Dec 2026).
- **Beta platform:** Vercel Services and its container runtime are in beta.
- **Seed dates:** the seeded events are dated 45 to 120 days after 13 Dec 2026. Once they pass, the list empties until the seed is run again with new event codes.

## Known limits

- **Tokens:** they last 60 minutes, with no refresh token. They are kept in `localStorage`, a trade-off against XSS that is explained in [D-05](docs/decisions.md#d-05-authentication).
- **Deleting:** there is no way to delete a user. There is no admin view of all bookings, and no flow to cancel an event and refund. Events cannot be given fewer seats ([SPEC.md §12](SPEC.md#12-out-of-scope-deferred)).
- **Book button:** it checks the start time when the page renders. A page left open past an event's start still shows **Book** until the server answers 409 `EVENT_ALREADY_STARTED`, which is then shown.
- **Expired session:** after a session expires, logging in returns to the events page, not the page you were on.
- **No rate limiting** or account lockout.
- **CORS:** the API's CORS list must hold the exact live origin, because behind Vercel's proxy it cannot tell that a request is same-origin. A Vercel preview URL has a different origin, so its POSTs would be refused (not tested).

## My AI Usage

### Tools

- **Claude Code** (Anthropic, model Claude Opus 5.5) did the work in the repository: research, spec, plan, code, tests, CI, deployment and these documents.
- **Claude on claude.ai** (chats) helped me plan the project, choose the stack, and draft the prompt for each phase, and its planning chat reviewed each phase's report before I started the next phase.

### How the work was organised

The project ran in five phases: planning, backend, frontend, CI with deployment and documentation, then a visual and interaction revamp of the web app. Each phase started from a prompt drafted in a claude.ai chat from my instructions, which I sent to Claude Code. All five phases ran in **one Claude Code session**. A **separate** Claude Code session did the one history rewrite described below. I first built an earlier attempt of this project in a different repository, then deleted it and started again with a clearer plan; its sessions and the claude.ai chats are included in [prompts/](prompts/README.md), unedited apart from redactions.

| Phase | Skills and connectors used in Claude Code | What the AI did |
|---|---|---|
| 1 Planning | Agent Skills `/spec` and `/plan`; Neon connector (region list, docs), Vercel connector (docs); web search | Checked versions and platform facts against official docs, wrote SPEC.md, PLAN.md and decisions D-01 to D-14 |
| 2 Backend | Agent Skills test-driven development, incremental implementation and `/review` | Built the API test-first: each rule as a failing test, then the code. It saw the two race tests fail against naive code before writing the conditional UPDATEs, then reviewed its own work and fixed what it found |
| 3 Frontend | ui-ux-pro-max (design direction), Impeccable (design context and audit), Agent Skills test-driven development and `/review`, Playwright | Chose and recorded the design direction, built the web app test-first, audited it (14/20) and fixed the findings, and wrote the Playwright walkthrough and screenshots |
| 4 Delivery | Agent Skills `/review`; Vercel connector (docs) and its Vercel Services skill; Vercel and Neon CLIs; Playwright | GitHub Actions CI, the container and Vercel configuration, the Neon database, the seed script, live checks, the test report and this README |
| 5 UI revamp | ui-ux-pro-max (colour search), Impeccable (shape, animate, delight, bolder, audit and its detector, polish), Agent Skills test-driven development and `/review`, Karpathy guidelines, Playwright at 360, 768 and 1280 px, Vercel connector | On a branch, refined the ticket design test-first: category colours, notched ticket cards, a modal ticket after booking that flies into a header wallet with a live count, My Bookings as a wallet with VOID stamps, skeletons. UI only: no API change ([D-23](docs/decisions.md#d-23-ui-revamp-refining-the-box-office-ticket-phase-5)) |

The Karpathy guidelines (simplest thing that works, surgical changes) were also loaded in the session.

### What I directed

- I set the stack (Java, with Incubyte's permission), the phases and their order, and the rules in [CLAUDE.md](CLAUDE.md): strict TDD with one commit per step, no history rewrites, no secrets in the repository, and the commit trailer format.
- I wrote and sent every phase prompt, and decided what each phase had to deliver.
- I asked for corrections to the Phase 1 plan before the backend was built. Those corrections are recorded in [D-15](docs/decisions.md#d-15-corrections-to-the-plan-at-the-start-of-phase-2).
- I told the agent to decide open questions itself and record them in [docs/decisions.md](docs/decisions.md) rather than ask me, and to stop only for logins, secrets or destructive actions.
- I did the Vercel and Neon logins myself.
- **I decided how transcripts are handled.** No agent reads or copies a transcript; I add them all to `prompts/` at the end ([D-16](docs/decisions.md#d-16-phases-1-and-2-share-one-transcript)).

### The co-author trailer correction

Every AI-assisted commit ends with `Co-authored-by: Claude <noreply@anthropic.com>`. The first commits used `Claude <AI@users.noreply.github.com>`, following the brief's example. GitHub credited that address to an unrelated user whose username is `AI`. I approved a one-time exception to the no-rewrite rule: a separate Claude Code session changed only that trailer line in each earlier commit, keeping every author, date and file tree. This was the only history rewrite ([D-18](docs/decisions.md#d-18-co-author-trailer-address-is-noreplyanthropiccom)).

### Reflection

- **What worked:** Strict TDD with an AI agent worked better than I expected. Because a failing test had to exist before any logic, every rule in the brief maps to a test I can point to. The clearest example was overselling: the concurrent-booking test first failed against a naive "read seats, then write" version, where all 20 simultaneous bookings succeeded for a 5-seat event, and passed only after the seat check and decrement became one conditional UPDATE. Writing decisions into docs/decisions.md as we went also meant I could see why each choice was made.
- **Two chats, two jobs:** I used one Claude chat for planning and writing prompts, and Claude Code for the work. Writing a prompt for each phase and reviewing each report before moving on forced me to state what "done" meant. [Add: one thing a review caught that you would have missed.]
- **Where I had to check and correct:** I rebuilt the whole project once. My first attempt used a stack I could not comfortably explain, so I restarted with Java and Spring Boot, which I know, and with a phased plan. I also caught a real mistake late: I had copied the brief's example co-author address, which GitHub links to an unrelated user, so a stranger showed up as a contributor. I fixed it with a one-time, checked history rewrite and recorded why. The lesson: check what a placeholder resolves to before copying it. [Add anything else you pushed back on.]
- **What AI did, and what I did:** The agent wrote nearly all the code, tests, CI and deployment. I chose the stack and the phases, set the rules (TDD, commit format, no secrets), sent and reviewed every phase, and tested the live app myself. Because I did not watch each line being written, I spent the last hours reading the code and using /rederive to practise explaining the main decisions: atomic seat updates, token handling, cancellation rules and the soft delete. [Edit this to match what you really did, and do it before you submit.]
- **What I would do differently:** Start with the clear plan and two-chat setup instead of the first rushed attempt, verify tool settings such as the commit attribution before the first commit, and keep each phase in its own Claude Code session so the history is easier to read.

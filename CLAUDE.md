# CLAUDE.md

Event Ticket Booking System: Spring Boot API in `backend/`, React SPA in `frontend/`.
Behaviour lives in `SPEC.md` (rule ids such as B7), work order in `PLAN.md`, reasons in `docs/decisions.md`.

## Rules

1. **Strict TDD, one commit per step.** First commit the failing test (`test:`), then the least code that makes it pass (`feat:`), then any cleanup (`refactor:`). Before the `test:` commit, run the test and show it failing for the expected reason, not a compile or wiring error.
   *Why:* the brief assesses a visible red-green-refactor history.
2. **Never rewrite history.** No squash, no `--amend` on pushed commits, no rebase, no force-push. The single exception was the developer-approved trailer correction of 12 Dec 2026, which changed only the co-author line (D-18).
   *Why:* the commit history itself is assessed. A rewrite erases the TDD evidence.
3. **Commit format.** Write the message to a file and run `git commit -F <file>`. This repo has `commit.cleanup=verbatim`. The message is a subject line, a blank line, a body, **two** blank lines, then this as the last line:
   `Co-authored-by: Claude <noreply@anthropic.com>`
   No other attribution line and no session link. Check it with `git log -1 --format=%B`. Every commit uses this address. The earlier `<AI@users.noreply.github.com>` trailers were corrected in one rewrite on 12 Dec 2026, because GitHub credited that address to an unrelated user named `AI` (D-18).
   *Why:* the brief requires two empty lines before the co-author trailer. Git's default cleanup would collapse them.
4. **SOLID, with layers kept apart.** Controllers handle HTTP only: mapping, validation and status codes. Services hold the business rules and transactions. Repositories hold SQL only. Dependencies point inward, through constructor injection.
   *Why:* each layer is testable on its own. Reviewers look for SOLID.
5. **Comments explain why, not what.** Keep them short, and only where the code cannot say it, such as why a seat UPDATE is conditional.
   *Why:* comments that narrate the code go stale and add noise.
6. **`prompts/` is raw evidence, added by the developer.** The developer copies every transcript into `prompts/` at the end of the project. No agent session reads, copies or edits any transcript, its own included, or anything under `.claude/projects`. Transcripts are never summarised, reformatted or edited; the only allowed change is redacting credentials, personal email addresses and local paths that reveal the user name, keeping each file valid JSONL.
   *Why:* the brief says edited history may lead to rejection, and a live session's file is incomplete.
7. **Tests are honest.** Unit tests are `*Test` (Surefire); integration tests are `*IT` (Failsafe). Never commit a red step that was not observed. A race test is run against the naive code until it fails, before the fix is written.
   *Why:* a fake red makes the TDD history worthless as evidence.
8. **No secrets in the repo.** DB URLs, the JWT secret and the admin password come from environment variables. Only `.env.example` with placeholders is committed. Check `git diff --cached` before every commit.
   **One deliberate exception:** the password of the live demo's admin, `demo-admin@example.com`, is published in the README so reviewers can try the admin screens. It guards only demo data, is used nowhere else, and was generated for this purpose (D-22). Every other credential of the live site (database, JWT secret, the seed user) stays out of the repo.
   *Why:* the repository will be public.
9. **Decisions go in `docs/decisions.md`.** Record the options, the choice and the reason. If code needs to differ from `SPEC.md`, update the spec first.
   *Why:* the interview will ask why. The spec stays the source of truth.

## Commands (available once Phase 2 scaffolds the projects)

- Backend tests and coverage: `cd backend && ./mvnw verify` (Docker must be running for Testcontainers). One test: `./mvnw test -Dtest=XTest` for a unit test, or `./mvnw verify -Dit.test=XIT -Dtest=none -Dsurefire.failIfNoSpecifiedTests=false` for an integration test.
- Local database: `docker compose -f backend/compose.yaml up -d`, with `POSTGRES_PASSWORD` set in the shell.
- Backend run: `cd backend && ./mvnw spring-boot:run` (needs the env vars listed in `.env.example`)
- Frontend: `cd frontend && npm run dev | npm test | npm run coverage | npm run typecheck | npm run build`
- End-to-end: start the API and `npm run dev`, then `cd frontend && npx playwright test` against an empty database (`frontend/e2e/README.md`).

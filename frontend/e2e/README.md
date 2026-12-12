# End-to-end walkthrough

Drives the running app with Playwright: a user registers, books, sells out an event and cancels; an admin creates, edits, adds seats and deletes. It then captures every screen at 360, 768 and 1280 px into `docs/screenshots/`.

The width tests reuse the user the walkthrough registers, so run the whole file, against an empty database:

```bash
docker compose -p eb-manual --env-file backend/.env -f backend/compose.yaml down -v   # fresh data
docker compose -p eb-manual --env-file backend/.env -f backend/compose.yaml up -d
# start the API (it runs the migrations) and `npm run dev` in frontend/, then:
cd frontend && set -a && . ../backend/.env && set +a && npx playwright test
```

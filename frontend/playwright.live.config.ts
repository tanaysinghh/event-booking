import { defineConfig, devices } from '@playwright/test'

// Checks the deployed demo, not a local app. Kept apart from ./e2e, which needs an empty database.
// LIVE_URL, ADMIN_EMAIL and ADMIN_PASSWORD come from the environment. See e2e-live/live-check.spec.ts.
export default defineConfig({
  testDir: './e2e-live',
  workers: 1,
  timeout: 180_000,
  expect: { timeout: 30_000 }, // a scaled-to-zero API takes several seconds to wake
  reporter: [['list']],
  use: { baseURL: process.env.LIVE_URL, trace: 'retain-on-failure' },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],
})

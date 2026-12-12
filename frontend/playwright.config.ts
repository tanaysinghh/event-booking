import { defineConfig, devices } from '@playwright/test'

// Drives the running app (API on 8080, Vite on 5173); start both first. See e2e/walkthrough.spec.ts.
export default defineConfig({
  testDir: './e2e',
  workers: 1,
  timeout: 120_000,
  reporter: [['list']],
  use: {
    baseURL: process.env.BASE_URL ?? 'http://127.0.0.1:5173',
    trace: 'retain-on-failure',
  },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],
})

import { defineConfig, devices } from '@playwright/test'

// Runs against an already started instance: E2E_BASE_URL (default http://localhost:8080).
export default defineConfig({
  testDir: 'e2e',
  testMatch: '*.e2e.ts',
  retries: 0,
  reporter: 'list',
  use: {
    baseURL: process.env.E2E_BASE_URL ?? 'http://localhost:8080',
    trace: 'retain-on-failure',
  },
  projects: [{ name: 'chromium', use: { ...devices['Desktop Chrome'] } }],
})

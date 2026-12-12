import { expect, test } from 'vitest'
import config from '../vite.config'

// The SPA calls /api on its own origin; Vite forwards it to the Spring Boot API (D-20).
test('the dev server runs on 5173 only and proxies /api to the API on 8080', () => {
  expect(config.server?.port).toBe(5173)
  expect(config.server?.strictPort).toBe(true)
  expect(config.server?.proxy?.['/api']).toMatchObject({ target: 'http://localhost:8080' })
})

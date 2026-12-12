import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { afterEach, expect, test, vi } from 'vitest'
import App from './App'
import { AuthProvider } from './auth/AuthContext'
import { loadSession, saveSession } from './auth/session'
import { page } from './test/fixtures'
import { ASHA, json, sessionFor, stubFetch } from './test/utils'

afterEach(() => vi.unstubAllGlobals())

function renderAt(route: string) {
  return render(
    <MemoryRouter initialEntries={[route]}>
      <AuthProvider>
        <App />
      </AuthProvider>
    </MemoryRouter>,
  )
}

test('a visitor without a session lands on the login page', () => {
  renderAt('/')

  expect(screen.getByRole('heading', { name: 'Log in' })).toBeInTheDocument()
})

test('a logged-in user sees the events, their name and a way to log out', async () => {
  stubFetch(json(200, page([])))
  saveSession(sessionFor(ASHA))
  renderAt('/')

  expect(await screen.findByRole('heading', { name: 'Upcoming events' })).toBeInTheDocument()
  expect(screen.getByRole('navigation', { name: 'Main' })).toHaveTextContent('Asha')

  await userEvent.click(screen.getByRole('button', { name: 'Log out' }))

  expect(screen.getByRole('heading', { name: 'Log in' })).toBeInTheDocument()
  expect(loadSession()).toBeNull()
})

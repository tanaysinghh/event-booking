import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { useEffect } from 'react'
import { Route } from 'react-router'
import { afterEach, describe, expect, test, vi } from 'vitest'
import { api } from '../api/client'
import { ASHA, authResponse, json, problem, renderApp, sessionFor, stubFetch } from '../test/utils'
import { LoginPage } from './LoginPage'
import { RegisterPage } from './RegisterPage'
import { RequireAuth } from './RequireAuth'
import { loadSession } from './session'

afterEach(() => vi.unstubAllGlobals())

const routes = (
  <>
    <Route path="/login" element={<LoginPage />} />
    <Route path="/register" element={<RegisterPage />} />
    <Route element={<RequireAuth />}>
      <Route path="/" element={<p>Events home</p>} />
    </Route>
  </>
)

async function fillLogin(email: string, password: string) {
  await userEvent.type(screen.getByLabelText('Email'), email)
  await userEvent.type(screen.getByLabelText('Password'), password)
  await userEvent.click(screen.getByRole('button', { name: 'Log in' }))
}

describe('login', () => {
  test('checks the fields before calling the server', async () => {
    const fetchMock = stubFetch(json(200, {}))
    renderApp(routes, { route: '/login' })

    await userEvent.click(screen.getByRole('button', { name: 'Log in' }))

    expect(screen.getByLabelText('Email')).toHaveAccessibleDescription(/enter your email/i)
    expect(screen.getByLabelText('Password')).toHaveAccessibleDescription(/enter your password/i)
    expect(fetchMock).not.toHaveBeenCalled()
  })

  test('a wrong password shows the server message and code on the form and logs nobody out', async () => {
    stubFetch(problem(401, 'INVALID_CREDENTIALS', 'Email or password is incorrect.'))
    renderApp(routes, { route: '/login' })

    await fillLogin('asha@example.com', 'wrong-pass')

    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('Email or password is incorrect.')
    expect(alert).toHaveTextContent('INVALID_CREDENTIALS')
    expect(screen.getByRole('button', { name: 'Log in' })).toBeInTheDocument()
    expect(loadSession()).toBeNull()
  })

  test('a network failure is explained instead of failing silently', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')))
    renderApp(routes, { route: '/login' })

    await fillLogin('asha@example.com', 's3cret-pass')

    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent(/could not reach the server/i)
    expect(alert).toHaveTextContent('NETWORK_ERROR')
  })

  test('success stores the session and opens the events page', async () => {
    stubFetch(json(200, authResponse(ASHA)))
    renderApp(routes, { route: '/login' })

    await fillLogin('asha@example.com', 's3cret-pass')

    expect(await screen.findByText('Events home')).toBeInTheDocument()
    expect(loadSession()).toMatchObject({ token: 'token-1', user: { email: 'asha@example.com' } })
  })
})

describe('register', () => {
  async function fillRegister(name: string, email: string, password: string) {
    if (name) await userEvent.type(screen.getByLabelText('Name'), name)
    if (email) await userEvent.type(screen.getByLabelText('Email'), email)
    if (password) await userEvent.type(screen.getByLabelText('Password'), password)
    await userEvent.click(screen.getByRole('button', { name: 'Create account' }))
  }

  test.each([
    ['short12', /at least 8 characters/i],
    ['p'.repeat(73), /at most 72 characters/i],
    ['€'.repeat(30), /too long/i],
  ])('rejects the password %#', async (password, message) => {
    const fetchMock = stubFetch(json(201, authResponse(ASHA)))
    renderApp(routes, { route: '/register' })

    await fillRegister('Asha', 'asha@example.com', password)

    expect(screen.getByLabelText('Password')).toHaveAccessibleDescription(message)
    expect(fetchMock).not.toHaveBeenCalled()
  })

  test('puts a server field error next to its field', async () => {
    stubFetch(problem(400, 'VALIDATION_FAILED', 'Invalid request content.', [{ field: 'name', message: 'size must be between 0 and 100' }]))
    renderApp(routes, { route: '/register' })

    await fillRegister('Asha', 'asha@example.com', 's3cret-pass')

    await waitFor(() => expect(screen.getByLabelText('Name')).toHaveAccessibleDescription('size must be between 0 and 100'))
    expect(screen.getByRole('alert')).toHaveTextContent('VALIDATION_FAILED')
  })

  test('shows a taken email with its code', async () => {
    stubFetch(problem(409, 'EMAIL_ALREADY_REGISTERED', 'An account with this email already exists.'))
    renderApp(routes, { route: '/register' })

    await fillRegister('Asha', 'asha@example.com', 's3cret-pass')

    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('An account with this email already exists.')
    expect(alert).toHaveTextContent('EMAIL_ALREADY_REGISTERED')
  })

  test('success logs the new user in', async () => {
    stubFetch(json(201, authResponse(ASHA)))
    renderApp(routes, { route: '/register' })

    await fillRegister('Asha', 'asha@example.com', 's3cret-pass')

    expect(await screen.findByText('Events home')).toBeInTheDocument()
    expect(loadSession()?.user.name).toBe('Asha')
  })
})

describe('session', () => {
  test('protected pages send a logged-out visitor to the login page', () => {
    renderApp(routes, { route: '/' })

    expect(screen.getByRole('heading', { name: 'Log in' })).toBeInTheDocument()
  })

  test('a stored session that has expired counts as logged out', () => {
    renderApp(routes, { route: '/', session: sessionFor(ASHA, '2000-01-01T00:00:00Z') })

    expect(screen.getByRole('heading', { name: 'Log in' })).toBeInTheDocument()
    expect(loadSession()).toBeNull()
  })

  test('a 401 UNAUTHENTICATED from any request ends the session with an explanation', async () => {
    stubFetch(problem(401, 'UNAUTHENTICATED', 'A valid bearer token is required.'))
    function CallsTheApi() {
      useEffect(() => {
        api('GET', '/api/events').catch(() => {})
      }, [])
      return <p>Events home</p>
    }
    renderApp(
      <>
        <Route path="/login" element={<LoginPage />} />
        <Route path="/" element={<CallsTheApi />} />
      </>,
      { route: '/', session: sessionFor(ASHA) },
    )

    expect(await screen.findByRole('heading', { name: 'Log in' })).toBeInTheDocument()
    expect(screen.getByRole('status')).toHaveTextContent(/session has ended/i)
    expect(loadSession()).toBeNull()
  })
})

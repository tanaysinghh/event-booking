import { render } from '@testing-library/react'
import type { ReactNode } from 'react'
import { MemoryRouter, Routes } from 'react-router'
import { vi } from 'vitest'
import type { User } from '../api/types'
import { AuthProvider } from '../auth/AuthContext'
import { saveSession, type Session } from '../auth/session'

export const ASHA: User = { id: 1, name: 'Asha', email: 'asha@example.com', role: 'USER' }
export const ADMIN: User = { id: 2, name: 'Admin', email: 'admin@example.com', role: 'ADMIN' }

export const sessionFor = (user: User, expiresAt = '2999-01-01T00:00:00Z'): Session => ({
  token: `token-${user.id}`,
  expiresAt,
  user,
})

/** Renders routes inside a memory router and the real AuthProvider, optionally already logged in. */
export function renderApp(routes: ReactNode, { route = '/', session }: { route?: string; session?: Session } = {}) {
  if (session) saveSession(session)
  return render(
    <MemoryRouter initialEntries={[route]}>
      <AuthProvider>
        <Routes>{routes}</Routes>
      </AuthProvider>
    </MemoryRouter>,
  )
}

export const json = (status: number, body: unknown) =>
  new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } })

export const problem = (status: number, code: string, detail: string, errors?: { field: string; message: string }[]) =>
  new Response(JSON.stringify({ type: 'about:blank', title: 'x', status, detail, code, errors }), {
    status,
    headers: { 'Content-Type': 'application/problem+json' },
  })

/** Stubs fetch; each call takes the next response, the last one repeats. */
export function stubFetch(...responses: (Response | (() => Response | Promise<Response>))[]) {
  let call = 0
  const mock = vi.fn(async (_input: RequestInfo | URL, _init?: RequestInit) => {
    const next = responses[Math.min(call++, responses.length - 1)]
    return typeof next === 'function' ? next() : next.clone()
  })
  vi.stubGlobal('fetch', mock)
  return mock
}

export const authResponse = (user: User) => ({ token: `token-${user.id}`, tokenType: 'Bearer', expiresAt: '2999-01-01T00:00:00Z', user })

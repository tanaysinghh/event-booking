import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react'
import { useNavigate } from 'react-router'
import { api, configureClient } from '../api/client'
import type { AuthResponse } from '../api/types'
import { clearSession, endSession, loadSession, onSessionEnded, saveSession, type Session } from './session'

// Wired once at import, before any component renders, so even a child's first request carries the token.
configureClient({ getToken: () => loadSession()?.token ?? null, onUnauthenticated: endSession })

export const SESSION_ENDED_NOTICE = 'Your session has ended. Please log in again.'

type Auth = {
  session: Session | null
  login: (email: string, password: string) => Promise<void>
  register: (name: string, email: string, password: string) => Promise<void>
  logout: () => void
}

const AuthContext = createContext<Auth | null>(null)

export function AuthProvider({ children }: { children: ReactNode }) {
  const navigate = useNavigate()
  const [session, setSession] = useState<Session | null>(() => loadSession())

  useEffect(
    () =>
      onSessionEnded(() => {
        setSession(null)
        navigate('/login', { replace: true, state: { notice: SESSION_ENDED_NOTICE } })
      }),
    [navigate],
  )

  const start = useCallback((response: AuthResponse) => {
    const next = { token: response.token, expiresAt: response.expiresAt, user: response.user }
    saveSession(next)
    setSession(next)
  }, [])

  const value = useMemo<Auth>(
    () => ({
      session,
      login: async (email, password) => start(await api<AuthResponse>('POST', '/api/auth/login', { email, password })),
      register: async (name, email, password) =>
        start(await api<AuthResponse>('POST', '/api/auth/register', { name, email, password })),
      logout: () => {
        clearSession()
        setSession(null)
        navigate('/login', { replace: true })
      },
    }),
    [session, start, navigate],
  )

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth(): Auth {
  const auth = useContext(AuthContext)
  if (!auth) throw new Error('useAuth must be used inside AuthProvider')
  return auth
}

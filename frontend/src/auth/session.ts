import type { User } from '../api/types'

export type Session = { token: string; expiresAt: string; user: User }

const KEY = 'eb.session'
const listeners = new Set<() => void>()

/** The stored session, or null if there is none or it has expired (D-05: 60-minute tokens in localStorage). */
export function loadSession(now = new Date()): Session | null {
  const raw = localStorage.getItem(KEY)
  if (!raw) return null
  try {
    const session = JSON.parse(raw) as Session
    if (new Date(session.expiresAt).getTime() > now.getTime()) return session
  } catch {
    // A corrupt entry is treated like an expired one.
  }
  clearSession()
  return null
}

export const saveSession = (session: Session): void => localStorage.setItem(KEY, JSON.stringify(session))

export const clearSession = (): void => localStorage.removeItem(KEY)

/** Called when the server rejects the token; every subscriber (the AuthProvider) reacts. */
export function endSession(): void {
  clearSession()
  listeners.forEach((listener) => listener())
}

export function onSessionEnded(listener: () => void): () => void {
  listeners.add(listener)
  return () => listeners.delete(listener)
}

import type { User } from '../api/types'

export type Session = { token: string; expiresAt: string; user: User }
export const loadSession = (): Session | null => null
export const saveSession = (_session: Session): void => {}
export const clearSession = (): void => {}

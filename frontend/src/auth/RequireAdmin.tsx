import { Navigate, Outlet } from 'react-router'
import { useAuth } from './AuthContext'

/** Hides admin screens from normal users; the API enforces the same rule with 403 (A9). */
export function RequireAdmin() {
  const { session } = useAuth()
  if (session?.user.role !== 'ADMIN') return <Navigate to="/" replace />
  return <Outlet />
}

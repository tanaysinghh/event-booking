import { SignOut, Ticket } from '@phosphor-icons/react'
import { NavLink, Outlet } from 'react-router'
import { useAuth } from '../auth/AuthContext'

const navClass = ({ isActive }: { isActive: boolean }) =>
  `rounded-full px-3 py-2 text-sm font-semibold ${isActive ? 'bg-ink text-paper' : 'hover:bg-paper-deep'}`

export function AppShell() {
  const { session, logout } = useAuth()
  return (
    <div className="min-h-dvh">
      <a href="#main" className="sr-only focus:not-sr-only focus:absolute focus:left-4 focus:top-4 focus:z-50 focus:rounded focus:bg-card focus:p-2">
        Skip to content
      </a>
      <header className="border-b-2 border-ink bg-marigold">
        <nav aria-label="Main" className="mx-auto flex max-w-6xl flex-wrap items-center gap-x-4 gap-y-2 px-4 py-3">
          <NavLink to="/" className="mr-auto flex items-center gap-2 font-display text-xl">
            <Ticket size={26} weight="duotone" aria-hidden="true" /> Box Office
          </NavLink>
          <NavLink to="/" end className={navClass}>
            Events
          </NavLink>
          <NavLink to="/bookings" className={navClass}>
            My bookings
          </NavLink>
          {session?.user.role === 'ADMIN' && (
            <NavLink to="/admin/events/new" className={navClass}>
              New event
            </NavLink>
          )}
          <span className="text-sm">
            <span className="sr-only">Signed in as </span>
            {session?.user.name}
          </span>
          <button type="button" onClick={logout} className="flex min-h-11 items-center gap-1 rounded-full px-3 text-sm font-semibold hover:bg-paper-deep">
            <SignOut size={18} aria-hidden="true" /> Log out
          </button>
        </nav>
      </header>
      <main id="main" className="mx-auto max-w-6xl px-4 py-8">
        <Outlet />
      </main>
    </div>
  )
}

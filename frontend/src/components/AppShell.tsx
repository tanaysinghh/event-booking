import { SignOut, Ticket, UserCircle } from '@phosphor-icons/react'
import { NavLink, Outlet } from 'react-router'
import { useAuth } from '../auth/AuthContext'

const navClass = ({ isActive }: { isActive: boolean }) =>
  `inline-flex min-h-11 items-center rounded-full px-3 text-sm font-semibold ${isActive ? 'bg-ink text-paper' : 'hover:bg-paper-deep/60'}`

export function AppShell() {
  const { session, logout } = useAuth()
  return (
    <div className="min-h-dvh">
      <a href="#main" className="sr-only focus:not-sr-only focus:absolute focus:left-4 focus:top-4 focus:z-50 focus:rounded focus:bg-card focus:p-2">
        Skip to content
      </a>
      <header className="border-b-2 border-ink bg-marigold">
        {/* Phone: brand and account on one row, the section links below. Wider: one row. */}
        <nav aria-label="Main" className="mx-auto flex max-w-6xl flex-wrap items-center gap-x-3 gap-y-1 px-4 py-2">
          <NavLink to="/" className="mr-auto flex min-h-11 items-center gap-2 font-display text-xl">
            <Ticket size={26} weight="duotone" aria-hidden="true" /> Box Office
          </NavLink>
          <div className="order-3 flex basis-full flex-wrap gap-1 sm:order-2 sm:basis-auto">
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
          </div>
          <div className="order-2 flex items-center gap-1 sm:order-3">
            {/* Below 400 px the name is for screen readers only, so the header keeps to two rows. */}
            <span className="flex items-center gap-1 text-sm text-ink">
              <UserCircle size={20} aria-hidden="true" className="hidden min-[400px]:block" />
              <span className="sr-only">Signed in as </span>
              <span className="sr-only max-w-[9rem] truncate min-[400px]:not-sr-only">{session?.user.name}</span>
            </span>
            <button type="button" onClick={logout} className="flex min-h-11 items-center gap-1 rounded-full px-3 text-sm font-semibold hover:bg-paper-deep/60">
              <SignOut size={18} aria-hidden="true" /> Log out
            </button>
          </div>
        </nav>
      </header>
      <main id="main" className="mx-auto max-w-6xl px-4 py-8">
        <Outlet />
      </main>
    </div>
  )
}

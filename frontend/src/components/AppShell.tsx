import { SignOut, Ticket, UserCircle, Wallet as WalletIcon } from '@phosphor-icons/react'
import { useEffect, useId, useRef } from 'react'
import { NavLink, Outlet } from 'react-router'
import { useAuth } from '../auth/AuthContext'
import { useWallet, WalletProvider } from '../wallet/WalletContext'

const navClass = ({ isActive }: { isActive: boolean }) =>
  `inline-flex min-h-11 items-center gap-1.5 rounded-full px-3 text-sm font-semibold ${isActive ? 'bg-ink text-paper' : 'hover:bg-paper-deep/60'}`

export function AppShell() {
  return (
    <WalletProvider>
      <Shell />
    </WalletProvider>
  )
}

function Shell() {
  const { session, logout } = useAuth()
  const { count, target, landings } = useWallet()
  const walletId = useId()
  const headerRef = useRef<HTMLElement>(null)
  useStickyHeaderOffset(headerRef)
  return (
    <div className="min-h-dvh">
      <a href="#main" className="sr-only focus:not-sr-only focus:absolute focus:left-4 focus:top-4 focus:z-50 focus:rounded focus:bg-card focus:p-2">
        Skip to content
      </a>
      <header ref={headerRef} className="site-header bg-marigold">
        {/* Phone: brand and account on one row, the section links below. Wider: one row. */}
        <nav aria-label="Main" className="mx-auto flex max-w-6xl flex-wrap items-center gap-x-3 gap-y-1 px-4 py-2">
          <NavLink to="/" className="mr-auto flex min-h-11 items-center gap-2 font-display text-2xl">
            <Ticket size={30} weight="duotone" aria-hidden="true" /> Box Office
          </NavLink>
          <div className="order-3 flex basis-full flex-wrap gap-1 sm:order-2 sm:basis-auto">
            <NavLink to="/" end className={navClass}>
              Events
            </NavLink>
            <NavLink ref={target} to="/bookings" className={navClass} aria-describedby={count ? walletId : undefined}>
              <WalletIcon size={18} aria-hidden="true" /> My bookings
              {/* Keyed so the badge pops again when the count changes or a ticket lands. */}
              {count ? (
                <span key={`${count}-${landings}`} className="wallet-badge" aria-hidden="true">
                  {count}
                </span>
              ) : null}
            </NavLink>
            {count ? (
              <span id={walletId} className="sr-only">
                {count} upcoming {count === 1 ? 'booking' : 'bookings'}
              </span>
            ) : null}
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

// The header is sticky and wraps to two rows on phones. Publishing its height lets
// scroll-padding keep whatever Tab scrolls to below it, not hidden under it.
function useStickyHeaderOffset(headerRef: React.RefObject<HTMLElement | null>) {
  useEffect(() => {
    const header = headerRef.current
    if (!header || typeof ResizeObserver === 'undefined') return
    const root = document.documentElement
    const observer = new ResizeObserver(() => root.style.setProperty('--header-height', `${header.offsetHeight}px`))
    observer.observe(header)
    return () => {
      observer.disconnect()
      root.style.removeProperty('--header-height')
    }
  }, [headerRef])
}

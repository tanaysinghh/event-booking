import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode, type RefObject } from 'react'
import { myBookings } from '../api/bookings'
import { upcomingCount } from '../lib/bookingRules'

type Wallet = {
  /** Confirmed bookings of events that have not started; null while unknown or if it failed to load. */
  count: number | null
  refresh: () => void
  /** Bumps the badge when a ticket lands in the wallet. */
  landed: () => void
  landings: number
  /** The header link a closing ticket flies toward. */
  target: RefObject<HTMLAnchorElement | null>
}

// Pages rendered without the shell (and their tests) get a wallet that does nothing.
const WalletContext = createContext<Wallet>({ count: null, refresh: () => {}, landed: () => {}, landings: 0, target: { current: null } })

export function WalletProvider({ children }: { children: ReactNode }) {
  const [count, setCount] = useState<number | null>(null)
  const [landings, setLandings] = useState(0)
  const target = useRef<HTMLAnchorElement>(null)
  const latest = useRef(0)

  const refresh = useCallback(() => {
    const call = ++latest.current
    // The count is a nicety: if it cannot load, the header shows none and the page carries on.
    const settle = (next: number | null) => call === latest.current && setCount(next)
    myBookings()
      .then((bookings) => settle(upcomingCount(bookings, new Date())))
      .catch(() => settle(null))
  }, [])

  useEffect(refresh, [refresh])

  const landed = useCallback(() => setLandings((n) => n + 1), [])
  const value = useMemo(() => ({ count, refresh, landed, landings, target }), [count, refresh, landed, landings])
  return <WalletContext value={value}>{children}</WalletContext>
}

export const useWallet = (): Wallet => useContext(WalletContext)

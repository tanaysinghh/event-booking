import { Link } from 'react-router'
import { myBookings } from '../api/bookings'
import { Empty, Loading, LoadError } from '../components/LoadState'
import { useLoader } from '../lib/useLoader'
import { BookingItem } from './BookingItem'

export function MyBookingsPage() {
  const { state, reload, setState } = useLoader(myBookings)

  return (
    <section aria-labelledby="bookings-title">
      <h1 id="bookings-title" className="mb-6 font-display text-4xl">
        My bookings
      </h1>
      {state.status === 'loading' && <Loading label="Loading your bookings…" />}
      {state.status === 'error' && <LoadError error={state.error} onRetry={reload} />}
      {state.status === 'ready' &&
        (state.data.length === 0 ? (
          <Empty title="No bookings yet">
            <Link to="/" className="link">
              Browse events
            </Link>
          </Empty>
        ) : (
          // The wallet: a plain list of tickets, newest first, every control in view.
          // role=list: Safari drops list semantics once list-style is none, as Tailwind's reset makes it.
          <ul role="list" className="wallet stagger">
            {state.data.map((booking) => (
              <li key={booking.id}>
                <BookingItem
                  booking={booking}
                  onChange={(updated) =>
                    setState((s) => (s.status === 'ready' ? { ...s, data: s.data.map((b) => (b.id === updated.id ? updated : b)) } : s))
                  }
                />
              </li>
            ))}
          </ul>
        ))}
    </section>
  )
}

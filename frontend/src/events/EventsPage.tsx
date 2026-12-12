import { useCallback, useState } from 'react'
import { useLocation } from 'react-router'
import { listEvents } from '../api/events'
import { Empty, Loading, LoadError } from '../components/LoadState'
import { Paging } from '../components/Paging'
import { useLoader } from '../lib/useLoader'
import { EventCard } from './EventCard'

const PAGE_SIZE = 12

export function EventsPage() {
  const [page, setPage] = useState(0)
  const load = useCallback(() => listEvents(page, PAGE_SIZE), [page])
  const { state, reload } = useLoader(load)
  const notice = (useLocation().state as { notice?: string } | null)?.notice

  return (
    <section aria-labelledby="events-title">
      <h1 id="events-title" className="mb-6 font-display text-4xl">
        Upcoming events
      </h1>
      {notice && (
        <p role="status" className="notice-success mb-6">
          {notice}
        </p>
      )}
      {state.status === 'loading' && <Loading label="Loading events…" />}
      {state.status === 'error' && <LoadError error={state.error} onRetry={reload} />}
      {state.status === 'ready' &&
        (state.data.items.length === 0 ? (
          <Empty title="No upcoming events">Check back soon for new concerts, conferences, matches and plays.</Empty>
        ) : (
          <>
            <div className="grid gap-5 lg:grid-cols-2">
              {state.data.items.map((event) => (
                <EventCard key={event.id} event={event} />
              ))}
            </div>
            <Paging page={state.data.page} totalPages={state.data.totalPages} onPage={setPage} />
          </>
        ))}
    </section>
  )
}

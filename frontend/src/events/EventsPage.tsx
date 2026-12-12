import { useCallback, useState } from 'react'
import { useLocation } from 'react-router'
import { listEvents, searchEvents, type SearchCriteria } from '../api/events'
import { Empty, Loading, LoadError } from '../components/LoadState'
import { Paging } from '../components/Paging'
import { useLoader } from '../lib/useLoader'
import { BookAction } from './BookAction'
import { EventCard } from './EventCard'
import { SearchPanel } from './SearchPanel'

const PAGE_SIZE = 12

export function EventsPage() {
  const [page, setPage] = useState(0)
  // null means no filters: the plain upcoming list.
  const [criteria, setCriteria] = useState<SearchCriteria | null>(null)
  // Bumping the key remounts the panel, emptying its fields when filters are cleared from elsewhere.
  const [panelKey, setPanelKey] = useState(0)
  const load = useCallback(
    () => (criteria ? searchEvents(criteria, page, PAGE_SIZE) : listEvents(page, PAGE_SIZE)),
    [criteria, page],
  )
  const { state, reload, setState } = useLoader(load)
  const notice = (useLocation().state as { notice?: string } | null)?.notice

  // Show the new seat count straight away; the next load brings the server's figure.
  function takeSeats(eventId: number, tickets: number) {
    setState((s) =>
      s.status === 'ready'
        ? { ...s, data: { ...s.data, items: s.data.items.map((e) => (e.id === eventId ? { ...e, seatsAvailable: e.seatsAvailable - tickets } : e)) } }
        : s,
    )
  }

  function applySearch(next: SearchCriteria) {
    setCriteria(Object.keys(next).length ? next : null)
    setPage(0)
  }

  function clearFilters() {
    setCriteria(null)
    setPage(0)
    setPanelKey((k) => k + 1)
  }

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
      <SearchPanel key={panelKey} active={criteria !== null} onSearch={applySearch} onClear={clearFilters} />
      {state.status === 'loading' && <Loading label="Loading events…" />}
      {state.status === 'error' && <LoadError error={state.error} onRetry={reload} />}
      {state.status === 'ready' &&
        (state.data.items.length === 0 ? (
          criteria ? (
            <Empty title="No events match your search">Try fewer filters, or use Clear filters above.</Empty>
          ) : (
            <Empty title="No upcoming events">Check back soon for new concerts, conferences, matches and plays.</Empty>
          )
        ) : (
          <>
            <div className="grid gap-5 lg:grid-cols-2">
              {state.data.items.map((event) => (
                <EventCard key={event.id} event={event}>
                  <BookAction event={event} onBooked={(tickets) => takeSeats(event.id, tickets)} />
                </EventCard>
              ))}
            </div>
            <Paging page={state.data.page} totalPages={state.data.totalPages} onPage={setPage} />
          </>
        ))}
    </section>
  )
}

import { useCallback, useState } from 'react'
import { useLocation } from 'react-router'
import { AdminEventActions } from '../admin/AdminEventActions'
import type { Event } from '../api/types'
import { useAuth } from '../auth/AuthContext'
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
  const routeNotice = (useLocation().state as { notice?: string } | null)?.notice
  const [flash, setFlash] = useState<string | null>(null)
  const notice = flash ?? routeNotice
  const isAdmin = useAuth().session?.user.role === 'ADMIN'

  function updateItems(change: (items: Event[]) => Event[]) {
    setState((s) => (s.status === 'ready' ? { ...s, data: { ...s.data, items: change(s.data.items) } } : s))
  }

  // Show the new seat count straight away; the next load brings the server's figure.
  const takeSeats = (eventId: number, tickets: number) =>
    updateItems((items) => items.map((e) => (e.id === eventId ? { ...e, seatsAvailable: e.seatsAvailable - tickets } : e)))

  const replaceEvent = (updated: Event) => updateItems((items) => items.map((e) => (e.id === updated.id ? updated : e)))

  function removeEvent(deleted: Event) {
    updateItems((items) => items.filter((e) => e.id !== deleted.id))
    setFlash(`Deleted ${deleted.name}.`)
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
            <div className="stagger grid gap-5 lg:grid-cols-2">
              {state.data.items.map((event) => (
                <EventCard
                  key={event.id}
                  event={event}
                  admin={isAdmin && <AdminEventActions event={event} onUpdated={replaceEvent} onDeleted={removeEvent} />}
                >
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

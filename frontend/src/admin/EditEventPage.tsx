import { Link, useLocation, useNavigate } from 'react-router'
import { updateEvent } from '../api/events'
import type { Event } from '../api/types'
import { EventForm } from './EventForm'

/**
 * The API has no GET /api/events/{id} (SPEC §12), so the event travels from the card in router state.
 * Seats are not editable here: they change only through Add seats, bookings and cancellations (E7).
 */
export function EditEventPage() {
  const navigate = useNavigate()
  const event = (useLocation().state as { event?: Event } | null)?.event

  return (
    <section aria-labelledby="edit-event-title" className="ticket mx-auto max-w-2xl p-6 md:p-8">
      <h1 id="edit-event-title" className="mb-6 font-display text-3xl">
        Edit event
      </h1>
      {event ? (
        <EventForm
          initial={event}
          submitLabel="Save changes"
          onSubmit={async (input) => {
            const saved = await updateEvent(event.id, input)
            navigate('/', { state: { notice: `Saved ${saved.name}.` } })
          }}
        />
      ) : (
        <div className="space-y-4">
          <p>Open the event from the events list to edit it.</p>
          <Link to="/" className="btn-secondary">
            Back to events
          </Link>
        </div>
      )}
    </section>
  )
}

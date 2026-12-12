import { useNavigate } from 'react-router'
import { createEvent } from '../api/events'
import { EventForm } from './EventForm'

export function NewEventPage() {
  const navigate = useNavigate()
  return (
    <section aria-labelledby="new-event-title" className="ticket mx-auto max-w-2xl p-6 md:p-8">
      <h1 id="new-event-title" className="mb-6 font-display text-3xl">
        New event
      </h1>
      <EventForm
        submitLabel="Create event"
        onSubmit={async (input) => {
          const created = await createEvent(input)
          navigate('/', { state: { notice: `Created ${created.name}.` } })
        }}
      />
    </section>
  )
}

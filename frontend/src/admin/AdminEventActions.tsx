import { PencilSimple } from '@phosphor-icons/react'
import { useState, type FormEvent } from 'react'
import { Link } from 'react-router'
import { addSeats, deleteEvent } from '../api/events'
import type { Event } from '../api/types'
import { ConfirmAction } from '../components/ConfirmAction'
import { ErrorNotice } from '../components/ErrorNotice'
import { Field } from '../components/Field'

type Props = { event: Event; onUpdated: (event: Event) => void; onDeleted: (event: Event) => void }

/** Admin-only tools on a ticket card; the API enforces the same role with 403 (A9). */
export function AdminEventActions({ event, onUpdated, onDeleted }: Props) {
  const [addingSeats, setAddingSeats] = useState(false)
  const [seats, setSeats] = useState('')
  const [seatsError, setSeatsError] = useState<string>()
  const [failure, setFailure] = useState<unknown>(null)
  const [done, setDone] = useState<string | null>(null)

  async function submitSeats(e: FormEvent) {
    e.preventDefault()
    setDone(null)
    setFailure(null)
    // E13: a whole number from 1 to 1,000,000; the cap including booked tickets is the server's call.
    if (!/^\d{1,7}$/.test(seats.trim()) || Number(seats) < 1 || Number(seats) > 1_000_000) {
      setSeatsError('Enter a whole number from 1 to 1,000,000.')
      return
    }
    setSeatsError(undefined)
    try {
      const updated = await addSeats(event.id, Number(seats))
      onUpdated(updated)
      setDone(`Added ${Number(seats)} seats.`)
      setSeats('')
      setAddingSeats(false)
    } catch (error) {
      setFailure(error)
    }
  }

  async function remove() {
    setDone(null)
    setFailure(null)
    try {
      await deleteEvent(event.id)
      onDeleted(event)
    } catch (error) {
      setFailure(error)
    }
  }

  return (
    <div className="basis-full space-y-3 border-t-2 border-ink/80 pt-3">
      <p className="text-xs font-semibold uppercase tracking-wide text-ink-soft">Admin</p>
      {done && (
        <p role="status" className="notice-success">
          {done}
        </p>
      )}
      <ErrorNotice error={failure} />
      {addingSeats ? (
        <form onSubmit={submitSeats} noValidate className="flex flex-wrap items-end gap-2">
          <Field label="Seats to add" inputMode="numeric" value={seats} onChange={(e) => setSeats(e.target.value)} error={seatsError} className="w-40" />
          <button type="submit" className="btn-primary">
            Add
          </button>
          <button type="button" className="btn-secondary" onClick={() => { setAddingSeats(false); setSeatsError(undefined) }}>
            Not now
          </button>
        </form>
      ) : (
        <div className="flex flex-wrap gap-2">
          <Link to={`/admin/events/${event.id}/edit`} state={{ event }} className="btn-secondary" aria-label={`Edit ${event.name}`}>
            <PencilSimple size={16} aria-hidden="true" /> Edit
          </Link>
          <button type="button" className="btn-secondary" onClick={() => setAddingSeats(true)}>
            Add seats
          </button>
          <ConfirmAction label="Delete" prompt={`Delete ${event.name}?`} keepLabel="Keep event" confirmLabel="Yes, delete" onConfirm={remove} />
        </div>
      )}
    </div>
  )
}

import { Clock, MapPin } from '@phosphor-icons/react'
import { useId, type ReactNode } from 'react'
import type { Event } from '../api/types'
import { formatInr, toPaise } from '../lib/money'
import { dateStub, formatDateTime, startsIn } from '../lib/time'

// Ten or fewer seats is the point where people should hurry (D-23).
export const SCARCE_SEATS = 10
const seatsLabel = (seats: number) => `${seats <= SCARCE_SEATS ? 'Only ' : ''}${seats} ${seats === 1 ? 'seat' : 'seats'} left`

/** An event drawn as a ticket: date stub, tear line, details (D-19). */
export function EventCard({ event, children, admin }: { event: Event; children?: ReactNode; admin?: ReactNode }) {
  const titleId = useId()
  const stub = dateStub(event.startsAt)
  const countdown = startsIn(event.startsAt, new Date())
  return (
    <article aria-labelledby={titleId} className="ticket flex flex-col sm:flex-row">
      <div className="ticket-stub flex items-center gap-3 px-5 py-3 sm:w-28 sm:flex-col sm:justify-center sm:gap-0 sm:py-5" aria-hidden="true">
        <span className="text-sm font-semibold uppercase tracking-wide">{stub.weekday}</span>
        <span className="font-display text-4xl leading-none sm:my-1">{stub.day}</span>
        <span className="text-sm font-semibold uppercase tracking-wide">{stub.month}</span>
      </div>
      <div className="flex flex-1 flex-col gap-3 p-5">
        <div className="flex flex-wrap items-center gap-2">
          <span className="rounded-full bg-paper-deep px-2.5 py-0.5 text-xs font-semibold capitalize">
            {event.category.toLowerCase()}
          </span>
          <code className="code-chip bg-paper-deep">{event.code}</code>
        </div>
        <h2 id={titleId} className="font-display text-2xl leading-tight">
          {event.name}
        </h2>
        <ul className="space-y-1 text-sm text-ink-soft">
          <li className="flex items-center gap-2">
            <MapPin size={18} aria-hidden="true" /> {event.venue}
          </li>
          <li className="flex items-center gap-2">
            <Clock size={18} aria-hidden="true" /> <time dateTime={event.startsAt}>{formatDateTime(event.startsAt)}</time>
          </li>
          {countdown && <li className="pl-[26px] font-semibold text-ink">{countdown}</li>}
        </ul>
        <div className="mt-auto flex flex-wrap items-end justify-between gap-3 border-t border-dashed border-line pt-3">
          <p>
            <span className="price block text-2xl font-semibold">{formatInr(toPaise(event.ticketPrice))}</span>
            {/* Sold out is said once, beside the disabled Book button. */}
            {event.seatsAvailable > 0 && <span className="text-sm font-medium text-success">{seatsLabel(event.seatsAvailable)}</span>}
          </p>
          {children}
        </div>
        {admin}
      </div>
    </article>
  )
}

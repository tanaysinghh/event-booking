import { CheckCircle, Clock, MapPin, XCircle } from '@phosphor-icons/react'
import { useId, useState } from 'react'
import { cancelBooking } from '../api/bookings'
import type { Booking } from '../api/types'
import { ConfirmAction } from '../components/ConfirmAction'
import { ErrorNotice } from '../components/ErrorNotice'
import { canCancel } from '../lib/bookingRules'
import { formatInr, toPaise } from '../lib/money'
import { dateStub, formatDateTime, startsIn } from '../lib/time'
import { useWallet } from '../wallet/WalletContext'

type Props = { booking: Booking; onChange: (booking: Booking) => void }

export function BookingItem({ booking, onChange }: Props) {
  const titleId = useId()
  const [failure, setFailure] = useState<unknown>(null)
  const [done, setDone] = useState<string | null>(null)
  // Only a cancel made here stamps with a thud; bookings that arrive cancelled are simply stamped.
  const [stampLands, setStampLands] = useState(false)
  const wallet = useWallet()
  const stub = dateStub(booking.event.startsAt)
  const cancelled = booking.status === 'CANCELLED'
  const state = cancelled ? 'void' : startsIn(booking.event.startsAt, new Date()) === null ? 'started' : undefined
  const plural = `${booking.tickets} ${booking.tickets === 1 ? 'ticket' : 'tickets'}`

  async function cancel() {
    setFailure(null)
    try {
      onChange(await cancelBooking(booking.id))
      wallet.refresh()
      setStampLands(true)
      setDone(`Booking cancelled. Your ${plural} ${booking.tickets === 1 ? 'is' : 'are'} released.`)
    } catch (error) {
      setFailure(error)
    }
  }

  return (
    <article aria-labelledby={titleId} data-state={state} className="ticket flex flex-col sm:flex-row">
      <div className="ticket-stub flex items-center gap-3 px-5 py-3 sm:w-24 sm:flex-col sm:justify-center sm:gap-0" aria-hidden="true">
        <span className="text-xs font-semibold uppercase tracking-wide">{stub.weekday}</span>
        <span className="font-display text-3xl leading-none sm:my-1">{stub.day}</span>
        <span className="text-xs font-semibold uppercase tracking-wide">{stub.month}</span>
        {cancelled && (
          <span className={`void-stamp ${stampLands ? 'void-stamp-land' : ''}`} aria-hidden="true">
            VOID
          </span>
        )}
      </div>
      <div className="flex flex-1 flex-col gap-3 p-5">
        <div className="flex flex-wrap items-start justify-between gap-2">
          <div>
            <code className="code-chip bg-paper-deep">{booking.event.code}</code>
            <h2 id={titleId} className="mt-1 font-display text-xl leading-tight">
              {booking.event.name}
            </h2>
          </div>
          <span className={`inline-flex items-center gap-1 rounded-full px-2.5 py-1 text-sm font-semibold ${cancelled ? 'bg-danger-soft text-danger' : 'bg-success-soft text-success'}`}>
            {cancelled ? <XCircle size={16} aria-hidden="true" /> : <CheckCircle size={16} aria-hidden="true" />}
            {cancelled ? 'Cancelled' : 'Confirmed'}
          </span>
        </div>
        <ul className="space-y-1 text-sm text-ink-soft">
          <li className="flex items-center gap-2">
            <MapPin size={18} aria-hidden="true" /> {booking.event.venue}
          </li>
          <li className="flex items-center gap-2">
            <Clock size={18} aria-hidden="true" /> <time dateTime={booking.event.startsAt}>{formatDateTime(booking.event.startsAt)}</time>
          </li>
        </ul>
        {done && (
          <p role="status" className="notice-success">
            {done}
          </p>
        )}
        <ErrorNotice error={failure} />
        <div className="mt-auto flex flex-wrap items-center justify-between gap-3 border-t border-dashed border-line pt-3">
          <p>
            <span className="price text-lg font-semibold">{formatInr(toPaise(booking.totalPrice))}</span>
            <span className="ml-2 text-sm text-ink-soft">{plural}</span>
          </p>
          {canCancel(booking, new Date()) ? (
            <ConfirmAction
              label="Cancel booking"
              prompt={`Cancel ${plural} for ${booking.event.name}?`}
              keepLabel="Keep booking"
              confirmLabel="Yes, cancel"
              onConfirm={cancel}
            />
          ) : (
            !cancelled && <span className="text-sm text-ink-soft">Already started, so it can no longer be cancelled.</span>
          )}
        </div>
      </div>
    </article>
  )
}

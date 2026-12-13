import { Minus, Plus } from '@phosphor-icons/react'
import { useId, useRef, useState } from 'react'
import { bookTickets } from '../api/bookings'
import type { Booking, Event } from '../api/types'
import { ErrorNotice } from '../components/ErrorNotice'
import { bookability } from '../lib/bookingRules'
import { formatInr, totalPaise } from '../lib/money'
import { useWallet } from '../wallet/WalletContext'
import { TicketDialog } from './TicketDialog'

type Props = { event: Event; onBooked: (tickets: number) => void }

/** "Admit N": an inline quantity picker inside the ticket, so booking never leaves the list (U5). */
export function BookAction({ event, onBooked }: Props) {
  const reasonId = useId()
  const [open, setOpen] = useState(false)
  const [quantity, setQuantity] = useState('1')
  const [busy, setBusy] = useState(false)
  const [failure, setFailure] = useState<unknown>(null)
  const [booked, setBooked] = useState<string | null>(null)
  const [ticket, setTicket] = useState<Booking | null>(null)
  const bookRef = useRef<HTMLButtonElement>(null)
  const confirmationRef = useRef<HTMLParagraphElement>(null)
  const wallet = useWallet()

  const availability = bookability(event, new Date())
  const max = event.seatsAvailable
  const tickets = /^\d+$/.test(quantity) ? Number(quantity) : NaN
  const valid = tickets >= 1 && tickets <= max

  async function confirm() {
    setBusy(true)
    setFailure(null)
    try {
      const made = await bookTickets(event.id, tickets)
      setTicket(made)
      wallet.refresh()
      setBooked(`Booked ${tickets} ${tickets === 1 ? 'ticket' : 'tickets'}.`)
      setOpen(false)
      setQuantity('1')
      onBooked(tickets)
    } catch (error) {
      setFailure(error)
    } finally {
      setBusy(false)
    }
  }

  // Back to Book when it can be used again; after the last seat, to the confirmation instead.
  function ticketClosed() {
    setTicket(null)
    if (bookRef.current) bookRef.current.focus()
    else confirmationRef.current?.focus()
  }

  const confirmation = booked && (
    <p ref={confirmationRef} tabIndex={-1} role="status" className="notice-success w-full">
      {booked}
    </p>
  )
  const dialog = ticket && <TicketDialog booking={ticket} category={event.category} onClosed={ticketClosed} />

  if (!availability.canBook) {
    // Keep the confirmation: booking the last seat is exactly when this branch appears.
    return (
      <div className="flex basis-full flex-col items-end gap-3 sm:basis-auto">
        {confirmation}
        {dialog}
        <div className="flex items-center gap-3">
          <span id={reasonId} className="text-sm font-semibold text-danger">
            {availability.reason}
          </span>
          <button type="button" className="btn-primary" disabled aria-describedby={reasonId}>
            Book
          </button>
        </div>
      </div>
    )
  }

  return (
    <div className="flex basis-full flex-col items-end gap-3 sm:basis-auto">
      {confirmation}
      {dialog}
      {!open ? (
        <button ref={bookRef} type="button" className="btn-primary" onClick={() => { setBooked(null); setOpen(true) }}>
          Book
        </button>
      ) : (
        <div className="w-full space-y-3 rounded-xl border-2 border-ink bg-paper p-3">
          <div className="flex flex-wrap items-end justify-between gap-3">
            <div className="field">
              <label htmlFor={`${reasonId}-qty`}>Tickets</label>
              <div className="flex items-center gap-2">
                <button type="button" className="btn-secondary !px-3" aria-label="Fewer tickets" disabled={!(tickets > 1)} onClick={() => setQuantity(String(tickets - 1))}>
                  <Minus size={16} aria-hidden="true" />
                </button>
                <input
                  id={`${reasonId}-qty`}
                  // The Book button that had focus is gone; keep the keyboard user on this ticket.
                  autoFocus
                  type="number"
                  inputMode="numeric"
                  min={1}
                  max={max}
                  className="price !w-20 text-center"
                  value={quantity}
                  onChange={(e) => setQuantity(e.target.value)}
                  aria-describedby={`${reasonId}-total`}
                />
                <button type="button" className="btn-secondary !px-3" aria-label="More tickets" disabled={!(tickets < max)} onClick={() => setQuantity(String(tickets + 1))}>
                  <Plus size={16} aria-hidden="true" />
                </button>
              </div>
            </div>
            <p id={`${reasonId}-total`} data-testid="stub-preview" className="text-sm" aria-live="polite">
              {valid ? (
                <span className="stub-preview">
                  <span className="stub-preview-admit font-display">Admit {tickets}</span>{' '}
                  <span className="stub-preview-total">
                    Total <span className="price block text-xl font-semibold">{formatInr(totalPaise(event.ticketPrice, tickets))}</span>
                  </span>
                </span>
              ) : (
                <span className="text-danger">Choose 1 to {max} tickets.</span>
              )}
            </p>
          </div>
          <ErrorNotice error={failure} />
          <div className="flex flex-wrap justify-end gap-2">
            <button type="button" className="btn-secondary" onClick={() => setOpen(false)}>
              Not now
            </button>
            <button type="button" className="btn-primary" disabled={!valid || busy} onClick={confirm}>
              {busy ? 'Booking…' : 'Confirm booking'}
            </button>
          </div>
        </div>
      )}
    </div>
  )
}

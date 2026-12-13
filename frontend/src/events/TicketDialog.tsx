import { useEffect, useId, useRef } from 'react'
import { createPortal } from 'react-dom'
import type { Booking, Category } from '../api/types'
import { formatInr, toPaise } from '../lib/money'
import { formatDateTime } from '../lib/time'
import { useWallet } from '../wallet/WalletContext'
import { Barcode } from './Barcode'

type Props = { booking: Booking; category: Category; onClosed: () => void }

const reducedMotion = () => window.matchMedia?.('(prefers-reduced-motion: reduce)').matches ?? false

/** Keyframes that shrink the ticket into the wallet link in the header. */
function intoWallet(panel: HTMLElement, wallet: HTMLElement): Keyframe[] {
  const from = panel.getBoundingClientRect()
  const to = wallet.getBoundingClientRect()
  const dx = to.left + to.width / 2 - (from.left + from.width / 2)
  const dy = to.top + to.height / 2 - (from.top + from.height / 2)
  return [
    { transform: 'translate(0px, 0px) scale(1)', opacity: 1 },
    { transform: `translate(${dx}px, ${dy}px) scale(0.06)`, opacity: 0.25 },
  ]
}

/** The ticket a booking produces (slice 2, D-23). It stays until the user closes it. */
export function TicketDialog({ booking, category, onClosed }: Props) {
  const titleId = useId()
  const dialogRef = useRef<HTMLDialogElement>(null)
  const panelRef = useRef<HTMLDivElement>(null)
  const buttonRef = useRef<HTMLButtonElement>(null)
  const closing = useRef(false)
  const wallet = useWallet()

  useEffect(() => {
    const dialog = dialogRef.current
    if (!dialog?.open) dialog?.showModal()
    buttonRef.current?.focus()
  }, [])

  function close() {
    if (closing.current) return
    closing.current = true
    const dialog = dialogRef.current!
    const panel = panelRef.current!
    const finish = () => {
      dialog.close()
      wallet.landed()
    }
    if (typeof panel.animate !== 'function') return finish()

    const reduce = reducedMotion()
    const target = wallet.target.current
    const frames = reduce || !target ? [{ opacity: 1 }, { opacity: 0 }] : intoWallet(panel, target)
    const timing = reduce ? { duration: 160, easing: 'ease-out' } : { duration: 520, easing: 'cubic-bezier(0.55, 0, 0.8, 0.4)' }
    try {
      dialog.animate([{ opacity: 1 }, { opacity: 0 }], { ...timing, pseudoElement: '::backdrop', fill: 'forwards' })
    } catch {
      // Older engines cannot animate ::backdrop; the backdrop then just goes with the dialog.
    }
    panel.animate(frames, { ...timing, fill: 'forwards' }).finished.then(finish, finish)
  }

  const plural = `${booking.tickets} ${booking.tickets === 1 ? 'ticket' : 'tickets'}`
  return createPortal(
    <dialog
      ref={dialogRef}
      aria-labelledby={titleId}
      aria-describedby={`${titleId}-what`}
      className="ticket-dialog"
      onCancel={(e) => {
        e.preventDefault()
        close()
      }}
      onKeyDown={(e) => {
        if (e.key === 'Escape') {
          e.preventDefault()
          close()
        }
      }}
      onClose={onClosed}
    >
      <div ref={panelRef} className="ticket dialog-ticket" data-category={category.toLowerCase()}>
        <div className="ticket-stub dialog-stub flex items-baseline justify-between gap-3 px-6 py-4">
          <span id={`${titleId}-what`} className="text-sm font-semibold uppercase tracking-wide">
            Booking confirmed
          </span>
          <span className="font-display text-2xl">Admit {booking.tickets}</span>
        </div>
        <div className="space-y-4 px-6 pb-2 pt-7">
          <div>
            <code className="code-chip bg-paper-deep">{booking.event.code}</code>
            <h2 id={titleId} className="mt-2 font-display text-3xl leading-tight">
              {booking.event.name}
            </h2>
          </div>
          <dl className="ticket-facts grid grid-cols-2 gap-x-4 gap-y-3">
            <div className="col-span-2">
              <dt>Venue</dt>
              <dd>{booking.event.venue}</dd>
            </div>
            <div className="col-span-2">
              <dt>Date</dt>
              <dd>{formatDateTime(booking.event.startsAt)}</dd>
            </div>
            <div>
              <dt>Tickets</dt>
              <dd>{plural}</dd>
            </div>
            <div>
              <dt>Total</dt>
              <dd className="price">{formatInr(toPaise(booking.totalPrice))}</dd>
            </div>
            <div>
              <dt>Booking</dt>
              <dd className="price">#{booking.id}</dd>
            </div>
            <div>
              <dt>Status</dt>
              <dd>{booking.status === 'CONFIRMED' ? 'Confirmed' : 'Cancelled'}</dd>
            </div>
          </dl>
        </div>
        <div className="tear-line" aria-hidden="true" />
        <div className="space-y-4 px-6 pb-6 pt-4">
          <Barcode value={booking.id} />
          <button ref={buttonRef} type="button" className="btn-primary w-full" onClick={close}>
            Add to wallet
          </button>
        </div>
      </div>
    </dialog>,
    document.body,
  )
}

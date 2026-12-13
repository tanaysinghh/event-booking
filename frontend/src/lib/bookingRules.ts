import type { Booking, Event } from '../api/types'

export type Bookability = { canBook: true } | { canBook: false; reason: string }

const hasStarted = (startsAt: string, now: Date) => new Date(startsAt).getTime() <= now.getTime()

/**
 * Mirrors the server (B3, B4) so the Book button can explain itself; the server still decides.
 * Starting exactly now counts as started, and that reason wins over sold out.
 */
export function bookability(event: Event, now: Date): Bookability {
  if (hasStarted(event.startsAt, now)) return { canBook: false, reason: 'Already started' }
  if (event.seatsAvailable <= 0) return { canBook: false, reason: 'Sold out' }
  return { canBook: true }
}

/** Cancel is offered only where the server would accept it (B9, B11, B12). */
export const canCancel = (booking: Booking, now: Date): boolean =>
  booking.status === 'CONFIRMED' && !hasStarted(booking.event.startsAt, now)

/** What the header wallet counts: bookings that could still be used (or cancelled). */
export const upcomingCount = (bookings: Booking[], now: Date): number => bookings.filter((b) => canCancel(b, now)).length

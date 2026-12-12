import { expect, test } from 'vitest'
import type { Booking, Event } from '../api/types'
import { bookability, canCancel } from './bookingRules'

const NOW = new Date('2027-01-10T10:00:00Z')
const event = (overrides: Partial<Event> = {}): Event => ({
  id: 1, code: 'GIG', name: 'Gig', venue: 'Hall', category: 'CONCERT',
  startsAt: '2027-01-20T14:00:00Z', ticketPrice: 500, seatsAvailable: 10, ...overrides,
})

test('an upcoming event with seats can be booked', () => {
  expect(bookability(event(), NOW)).toEqual({ canBook: true })
})

test('a sold-out event cannot be booked, and says so', () => {
  expect(bookability(event({ seatsAvailable: 0 }), NOW)).toEqual({ canBook: false, reason: 'Sold out' })
})

test('an event that has started cannot be booked, even exactly at its start', () => {
  expect(bookability(event({ startsAt: '2027-01-10T10:00:00Z' }), NOW)).toEqual({ canBook: false, reason: 'Already started' })
})

test('started wins over sold out, as on the server', () => {
  expect(bookability(event({ startsAt: '2027-01-01T00:00:00Z', seatsAvailable: 0 }), NOW)).toEqual({ canBook: false, reason: 'Already started' })
})

const booking = (status: Booking['status'], startsAt: string): Booking => ({
  id: 9, event: { id: 1, code: 'GIG', name: 'Gig', venue: 'Hall', startsAt },
  tickets: 2, unitPrice: 500, totalPrice: 1000, status, bookedAt: '2027-01-01T00:00:00Z', cancelledAt: null,
})

test('only a confirmed booking for an event that has not started can be cancelled', () => {
  expect(canCancel(booking('CONFIRMED', '2027-01-20T14:00:00Z'), NOW)).toBe(true)
  expect(canCancel(booking('CANCELLED', '2027-01-20T14:00:00Z'), NOW)).toBe(false)
  expect(canCancel(booking('CONFIRMED', '2027-01-10T10:00:00Z'), NOW)).toBe(false)
})

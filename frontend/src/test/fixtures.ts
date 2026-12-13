import type { Booking, Event, Page } from '../api/types'

export const event = (overrides: Partial<Event> = {}): Event => ({
  id: 7,
  code: 'COLDPLAY-27',
  name: 'Coldplay Live',
  venue: 'DY Patil Stadium, Mumbai',
  category: 'CONCERT',
  startsAt: '2027-01-20T14:00:00Z',
  ticketPrice: 1499.5,
  seatsAvailable: 120,
  ...overrides,
})

/** A booking as POST /api/events/{id}/book returns it. */
export const booking = (overrides: Partial<Booking> = {}): Booking => ({
  id: 31,
  event: { id: 7, code: 'COLDPLAY-27', name: 'Coldplay Live', venue: 'DY Patil Stadium, Mumbai', startsAt: '2027-01-20T14:00:00Z' },
  tickets: 3,
  unitPrice: 1499.5,
  totalPrice: 4498.5,
  status: 'CONFIRMED',
  bookedAt: '2027-01-10T10:00:00Z',
  cancelledAt: null,
  ...overrides,
})

export const page = <T>(items: T[], overrides: Partial<Page<T>> = {}): Page<T> => ({
  items,
  page: 0,
  size: 12,
  totalItems: items.length,
  totalPages: items.length ? 1 : 0,
  ...overrides,
})

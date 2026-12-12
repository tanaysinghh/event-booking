import type { Event, Page } from '../api/types'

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

export const page = <T>(items: T[], overrides: Partial<Page<T>> = {}): Page<T> => ({
  items,
  page: 0,
  size: 12,
  totalItems: items.length,
  totalPages: items.length ? 1 : 0,
  ...overrides,
})

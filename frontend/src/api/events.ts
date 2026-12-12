import { api } from './client'
import type { Event, Page } from './types'

export const listEvents = (page: number, size: number) =>
  api<Page<Event>>('GET', `/api/events?page=${page}&size=${size}`)

/** Body of POST /api/events; PUT sends the same without seats (E7). */
export type EventInput = {
  code: string
  name: string
  venue: string
  category: string
  startsAt: string
  ticketPrice: number
  seatsAvailable?: number
}

export const createEvent = (input: EventInput) => api<Event>('POST', '/api/events', input)

/** Only the filters the user filled in, as the API's query parameter names (E5). */
export type SearchCriteria = Partial<Record<'name' | 'venue' | 'category' | 'from' | 'to' | 'minPrice' | 'maxPrice', string>>

export const searchEvents = (criteria: SearchCriteria, page: number, size: number) =>
  api<Page<Event>>('GET', `/api/events/search?${new URLSearchParams({ ...criteria, page: String(page), size: String(size) })}`)

export const updateEvent = (id: number, input: EventInput) => api<Event>('PUT', `/api/events/${id}`, input)

export const deleteEvent = (id: number) => api('DELETE', `/api/events/${id}`)

export const addSeats = (id: number, seats: number) => api<Event>('POST', `/api/events/${id}/add-seats`, { seats })

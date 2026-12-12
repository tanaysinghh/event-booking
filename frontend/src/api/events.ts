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

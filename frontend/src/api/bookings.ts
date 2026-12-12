import { api } from './client'
import type { Booking } from './types'

export const bookTickets = (eventId: number, tickets: number) =>
  api<Booking>('POST', `/api/events/${eventId}/book`, { tickets })

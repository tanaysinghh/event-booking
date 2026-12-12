import { api } from './client'
import type { Booking } from './types'

export const bookTickets = (eventId: number, tickets: number) =>
  api<Booking>('POST', `/api/events/${eventId}/book`, { tickets })

export const myBookings = () => api<Booking[]>('GET', '/api/bookings/me')

export const cancelBooking = (bookingId: number) => api<Booking>('POST', `/api/bookings/${bookingId}/cancel`)

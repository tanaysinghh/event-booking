export type Role = 'USER' | 'ADMIN'
export type Category = 'CONCERT' | 'CONFERENCE' | 'SPORTS' | 'THEATRE' | 'OTHER'
export const CATEGORIES: Category[] = ['CONCERT', 'CONFERENCE', 'SPORTS', 'THEATRE', 'OTHER']

export type User = { id: number; name: string; email: string; role: Role }
export type AuthResponse = { token: string; tokenType: string; expiresAt: string; user: User }

export type Event = {
  id: number
  code: string
  name: string
  venue: string
  category: Category
  startsAt: string
  ticketPrice: number
  seatsAvailable: number
}

export type Page<T> = { items: T[]; page: number; size: number; totalItems: number; totalPages: number }

export type BookingStatus = 'CONFIRMED' | 'CANCELLED'
export type Booking = {
  id: number
  event: Pick<Event, 'id' | 'code' | 'name' | 'venue' | 'startsAt'>
  tickets: number
  unitPrice: number
  totalPrice: number
  status: BookingStatus
  bookedAt: string
  cancelledAt: string | null
}

import type { Booking, Event } from '../api/types'

export type Bookability = { canBook: true } | { canBook: false; reason: string }
export const bookability = (_event: Event, _now: Date): Bookability => ({ canBook: true })
export const canCancel = (_booking: Booking, _now: Date): boolean => false

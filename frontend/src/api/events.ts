import { api } from './client'
import type { Event, Page } from './types'

export const listEvents = (page: number, size: number) =>
  api<Page<Event>>('GET', `/api/events?page=${page}&size=${size}`)

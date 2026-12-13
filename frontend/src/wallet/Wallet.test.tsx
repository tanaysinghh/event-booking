import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import App from '../App'
import type { Booking } from '../api/types'
import { AuthProvider } from '../auth/AuthContext'
import { saveSession } from '../auth/session'
import { booking, event, page } from '../test/fixtures'
import { ASHA, json, problem, sessionFor } from '../test/utils'

beforeEach(() => {
  vi.useFakeTimers({ toFake: ['Date'] })
  vi.setSystemTime(new Date('2027-01-10T10:00:00Z'))
})
afterEach(() => {
  vi.useRealTimers()
  vi.unstubAllGlobals()
  vi.restoreAllMocks()
})

const upcoming = booking({ id: 1 })
const cancelled = booking({ id: 2, status: 'CANCELLED', cancelledAt: '2027-01-09T00:00:00Z' })
const started = booking({ id: 3, event: { ...booking().event, startsAt: '2027-01-10T09:00:00Z' } })

/** A small in-memory API: bookings change when you book or cancel, as on the server. */
function fakeApi(initial: Booking[], { walletFails = false } = {}) {
  let bookings = [...initial]
  vi.stubGlobal(
    'fetch',
    vi.fn(async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = String(input)
      const method = init?.method ?? 'GET'
      if (method === 'GET' && url === '/api/bookings/me') {
        return walletFails ? problem(500, 'INTERNAL_ERROR', 'Something went wrong.') : json(200, bookings)
      }
      if (method === 'GET' && url.startsWith('/api/events')) return json(200, page([event()]))
      if (method === 'POST' && url === '/api/events/7/book') {
        const made = booking({ id: 40 + bookings.length })
        bookings = [made, ...bookings]
        return json(201, made)
      }
      const cancel = url.match(/^\/api\/bookings\/(\d+)\/cancel$/)
      if (method === 'POST' && cancel) {
        bookings = bookings.map((b) => (b.id === Number(cancel[1]) ? { ...b, status: 'CANCELLED', cancelledAt: '2027-01-10T10:00:00Z' } : b))
        return json(200, bookings.find((b) => b.id === Number(cancel[1])))
      }
      return problem(404, 'NOT_FOUND', `No fake for ${method} ${url}`)
    }),
  )
}

function show(route = '/') {
  saveSession(sessionFor(ASHA))
  return render(
    <MemoryRouter initialEntries={[route]}>
      <AuthProvider>
        <App />
      </AuthProvider>
    </MemoryRouter>,
  )
}

const wallet = () => screen.getByRole('link', { name: 'My bookings' })

async function bookOne() {
  const ticket = await screen.findByRole('article', { name: 'Coldplay Live' })
  await userEvent.click(within(ticket).getByRole('button', { name: 'Book' }))
  await userEvent.click(within(ticket).getByRole('button', { name: 'Confirm booking' }))
  return screen.findByRole('dialog')
}

test('the wallet counts confirmed bookings of events that have not started', async () => {
  fakeApi([upcoming, cancelled, started])
  show()

  await waitFor(() => expect(wallet()).toHaveAccessibleDescription('1 upcoming booking'))
})

test('booking adds to the count', async () => {
  fakeApi([upcoming])
  show()
  await waitFor(() => expect(wallet()).toHaveAccessibleDescription('1 upcoming booking'))

  await bookOne()

  await waitFor(() => expect(wallet()).toHaveAccessibleDescription('2 upcoming bookings'))
})

test('cancelling takes one away', async () => {
  fakeApi([upcoming, booking({ id: 5, event: { ...booking().event, id: 8, name: 'Jazz Night' } })])
  show('/bookings')
  await waitFor(() => expect(wallet()).toHaveAccessibleDescription('2 upcoming bookings'))

  const jazz = await screen.findByRole('article', { name: 'Jazz Night' })
  await userEvent.click(within(jazz).getByRole('button', { name: 'Cancel booking' }))
  await userEvent.click(within(jazz).getByRole('button', { name: 'Yes, cancel' }))

  await waitFor(() => expect(wallet()).toHaveAccessibleDescription('1 upcoming booking'))
})

test('a count that fails to load leaves the page working and shows no count', async () => {
  fakeApi([upcoming], { walletFails: true })
  show()

  expect(await screen.findByRole('article', { name: 'Coldplay Live' })).toBeInTheDocument()
  expect(wallet()).not.toHaveAccessibleDescription()
  expect(screen.queryByRole('alert')).not.toBeInTheDocument()
})

function stubMotion(reduce: boolean) {
  vi.stubGlobal('matchMedia', (query: string) => ({ matches: reduce && query.includes('reduce'), media: query, addEventListener() {}, removeEventListener() {} }))
  const animate = vi.fn(() => ({ finished: Promise.resolve(), cancel() {} }))
  Object.defineProperty(HTMLElement.prototype, 'animate', { configurable: true, writable: true, value: animate })
  return animate
}
afterEach(() => {
  delete (HTMLElement.prototype as { animate?: unknown }).animate
})

const keyframesOf = (animate: ReturnType<typeof stubMotion>) => (animate.mock.calls as unknown as [Keyframe[]][]).map(([frames]) => frames)

test('closing the ticket flies it toward the wallet', async () => {
  const animate = stubMotion(false)
  fakeApi([])
  show()
  await bookOne()

  await userEvent.click(screen.getByRole('button', { name: 'Add to wallet' }))

  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  expect(keyframesOf(animate).some((frames) => String(frames.at(-1)?.transform).includes('translate'))).toBe(true)
})

test('with reduced motion the ticket only fades as it closes', async () => {
  const animate = stubMotion(true)
  fakeApi([])
  show()
  await bookOne()

  await userEvent.click(screen.getByRole('button', { name: 'Add to wallet' }))

  await waitFor(() => expect(screen.queryByRole('dialog')).not.toBeInTheDocument())
  const frames = keyframesOf(animate)
  expect(frames.length).toBeGreaterThan(0)
  expect(frames.flat().every((frame) => frame.transform === undefined)).toBe(true)
})

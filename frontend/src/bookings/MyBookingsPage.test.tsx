import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { afterEach, beforeEach, describe, expect, test, vi } from 'vitest'
import App from '../App'
import type { Booking } from '../api/types'
import { AuthProvider } from '../auth/AuthContext'
import { saveSession } from '../auth/session'
import { ASHA, json, problem, sessionFor, stubFetch } from '../test/utils'

beforeEach(() => {
  vi.useFakeTimers({ toFake: ['Date'] })
  vi.setSystemTime(new Date('2027-01-10T10:00:00Z'))
})
afterEach(() => {
  vi.useRealTimers()
  vi.unstubAllGlobals()
})

const booking = (overrides: Partial<Booking> = {}): Booking => ({
  id: 9,
  event: { id: 7, code: 'COLDPLAY-27', name: 'Coldplay Live', venue: 'DY Patil Stadium, Mumbai', startsAt: '2027-01-20T14:00:00Z' },
  tickets: 2,
  unitPrice: 1499.5,
  totalPrice: 2999,
  status: 'CONFIRMED',
  bookedAt: '2027-01-05T09:00:00Z',
  cancelledAt: null,
  ...overrides,
})

function show() {
  saveSession(sessionFor(ASHA))
  return render(
    <MemoryRouter initialEntries={['/bookings']}>
      <AuthProvider>
        <App />
      </AuthProvider>
    </MemoryRouter>,
  )
}

const item = (name: string) => screen.findByRole('article', { name })

describe('my bookings', () => {
  test('lists the bookings with event, local time, tickets, total and status', async () => {
    const fetchMock = stubFetch(json(200, [booking()]))
    show()

    expect(screen.getByRole('status')).toHaveTextContent(/loading your bookings/i)
    const row = await item('Coldplay Live')
    expect(row).toHaveTextContent('COLDPLAY-27')
    expect(row).toHaveTextContent('DY Patil Stadium, Mumbai')
    expect(row).toHaveTextContent('Wed, 20 Jan, 2027, 7:30 pm')
    expect(row).toHaveTextContent('2 tickets')
    expect(row).toHaveTextContent('₹2,999.00')
    expect(row).toHaveTextContent('Confirmed')
    expect(String(fetchMock.mock.calls[0][0])).toBe('/api/bookings/me')
    expect(screen.getByRole('link', { name: 'My bookings' })).toHaveAttribute('aria-current', 'page')
  })

  test('offers Cancel only on confirmed bookings whose event has not started', async () => {
    stubFetch(
      json(200, [
        booking(),
        booking({ id: 10, status: 'CANCELLED', cancelledAt: '2027-01-06T00:00:00Z', event: { ...booking().event, id: 8, name: 'Jazz Night' } }),
        booking({ id: 11, event: { ...booking().event, id: 9, name: 'Morning Match', startsAt: '2027-01-10T09:00:00Z' } }),
      ]),
    )
    show()

    expect(within(await item('Coldplay Live')).getByRole('button', { name: 'Cancel booking' })).toBeInTheDocument()
    const cancelled = await item('Jazz Night')
    expect(within(cancelled).queryByRole('button', { name: 'Cancel booking' })).not.toBeInTheDocument()
    expect(cancelled).toHaveTextContent('Cancelled')
    const started = await item('Morning Match')
    expect(within(started).queryByRole('button', { name: 'Cancel booking' })).not.toBeInTheDocument()
    expect(started).toHaveTextContent(/already started/i)
  })

  test('cancelling asks first, then marks the booking cancelled', async () => {
    const fetchMock = stubFetch(
      json(200, [booking()]),
      json(200, booking({ status: 'CANCELLED', cancelledAt: '2027-01-10T10:00:00Z' })),
    )
    show()
    const row = await item('Coldplay Live')

    await userEvent.click(within(row).getByRole('button', { name: 'Cancel booking' }))
    expect(within(row).getByText('Cancel 2 tickets for Coldplay Live?')).toBeInTheDocument()
    await userEvent.click(within(row).getByRole('button', { name: 'Keep booking' }))
    // The header's wallet count also reads GET /api/bookings/me, so look for the cancel itself.
    const cancels = () => fetchMock.mock.calls.filter(([, init]) => init?.method === 'POST')
    expect(cancels()).toHaveLength(0)

    await userEvent.click(within(row).getByRole('button', { name: 'Cancel booking' }))
    await userEvent.click(within(row).getByRole('button', { name: 'Yes, cancel' }))

    expect(await within(row).findByRole('status')).toHaveTextContent('Booking cancelled. Your 2 tickets are released.')
    expect(row).toHaveTextContent('Cancelled')
    expect(within(row).queryByRole('button', { name: 'Cancel booking' })).not.toBeInTheDocument()
    expect(cancels().map(([url]) => String(url))).toEqual(['/api/bookings/9/cancel'])
  })

  test('a cancelled booking is stamped VOID for the eye only; a confirmed one is not', async () => {
    stubFetch(
      json(200, [
        booking(),
        booking({ id: 10, status: 'CANCELLED', cancelledAt: '2027-01-06T00:00:00Z', event: { ...booking().event, id: 8, name: 'Jazz Night' } }),
      ]),
    )
    show()

    expect(within(await item('Jazz Night')).getByText('VOID')).toHaveAttribute('aria-hidden', 'true')
    expect(within(await item('Coldplay Live')).queryByText('VOID')).not.toBeInTheDocument()
  })

  test('cancelling stamps the booking VOID and still says the seats are released', async () => {
    stubFetch(json(200, [booking()]), json(200, booking({ status: 'CANCELLED', cancelledAt: '2027-01-10T10:00:00Z' })))
    show()
    const row = await item('Coldplay Live')

    await userEvent.click(within(row).getByRole('button', { name: 'Cancel booking' }))
    await userEvent.click(within(row).getByRole('button', { name: 'Yes, cancel' }))

    expect(await within(row).findByText('VOID')).toBeInTheDocument()
    expect(within(row).getByRole('status')).toHaveTextContent('Your 2 tickets are released.')
  })

  test('a refusal is shown with its code', async () => {
    stubFetch(json(200, [booking()]), problem(409, 'BOOKING_ALREADY_CANCELLED', 'This booking is already cancelled.'))
    show()
    const row = await item('Coldplay Live')

    await userEvent.click(within(row).getByRole('button', { name: 'Cancel booking' }))
    await userEvent.click(within(row).getByRole('button', { name: 'Yes, cancel' }))

    const alert = await within(row).findByRole('alert')
    expect(alert).toHaveTextContent('This booking is already cancelled.')
    expect(alert).toHaveTextContent('BOOKING_ALREADY_CANCELLED')
  })

  test('with no bookings it points to the events', async () => {
    stubFetch(json(200, []))
    show()

    expect(await screen.findByText(/no bookings yet/i)).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Browse events' })).toHaveAttribute('href', '/')
  })

  test('a failed load shows the error and can try again', async () => {
    stubFetch(problem(500, 'INTERNAL_ERROR', 'Something went wrong on our side.'), json(200, [booking()]))
    show()

    expect(await screen.findByRole('alert')).toHaveTextContent('INTERNAL_ERROR')
    await userEvent.click(screen.getByRole('button', { name: 'Try again' }))
    expect(await item('Coldplay Live')).toBeInTheDocument()
  })
})

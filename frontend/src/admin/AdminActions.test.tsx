import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { afterEach, beforeEach, describe, expect, test, vi } from 'vitest'
import App from '../App'
import type { User } from '../api/types'
import { AuthProvider } from '../auth/AuthContext'
import { saveSession } from '../auth/session'
import { event, page } from '../test/fixtures'
import { ADMIN, ASHA, json, problem, sessionFor, stubShellFetch } from '../test/utils'

beforeEach(() => {
  vi.useFakeTimers({ toFake: ['Date'] })
  vi.setSystemTime(new Date('2027-01-10T10:00:00Z'))
})
afterEach(() => {
  vi.useRealTimers()
  vi.unstubAllGlobals()
})

function show(user: User = ADMIN, route = '/') {
  saveSession(sessionFor(user))
  return render(
    <MemoryRouter initialEntries={[route]}>
      <AuthProvider>
        <App />
      </AuthProvider>
    </MemoryRouter>,
  )
}

const card = () => screen.findByRole('article', { name: 'Coldplay Live' })
const call = (fetchMock: ReturnType<typeof stubShellFetch>, n: number) => ({
  url: String(fetchMock.mock.calls[n][0]),
  method: fetchMock.mock.calls[n][1]!.method,
  body: fetchMock.mock.calls[n][1]!.body ? JSON.parse(String(fetchMock.mock.calls[n][1]!.body)) : undefined,
})

test('admin actions are hidden from normal users', async () => {
  stubShellFetch(json(200, page([event()])))
  show(ASHA)

  const ticket = await card()
  expect(within(ticket).queryByRole('link', { name: /edit/i })).not.toBeInTheDocument()
  expect(within(ticket).queryByRole('button', { name: /delete/i })).not.toBeInTheDocument()
  expect(within(ticket).queryByRole('button', { name: /add seats/i })).not.toBeInTheDocument()
})

describe('editing an event', () => {
  async function openEdit(fetchMock: ReturnType<typeof stubShellFetch>) {
    show()
    await userEvent.click(within(await card()).getByRole('link', { name: 'Edit Coldplay Live' }))
    expect(await screen.findByRole('heading', { name: 'Edit event' })).toBeInTheDocument()
    return fetchMock
  }

  test('the form is filled in, has no seats field, and sends the original start time if untouched', async () => {
    const fetchMock = await openEdit(stubShellFetch(json(200, page([event()])), json(200, event({ name: 'Coldplay: Spheres' })), json(200, page([event()]))))

    expect(screen.getByLabelText('Name')).toHaveValue('Coldplay Live')
    expect(screen.getByLabelText('Starts at')).toHaveValue('2027-01-20T19:30')
    expect(screen.getByLabelText('Ticket price (₹)')).toHaveValue('1499.5')
    expect(screen.queryByLabelText('Seats')).not.toBeInTheDocument()

    await userEvent.clear(screen.getByLabelText('Name'))
    await userEvent.type(screen.getByLabelText('Name'), 'Coldplay: Spheres')
    await userEvent.click(screen.getByRole('button', { name: 'Save changes' }))

    expect(await screen.findByRole('status')).toHaveTextContent('Saved Coldplay: Spheres.')
    expect(call(fetchMock, 1)).toEqual({
      url: '/api/events/7',
      method: 'PUT',
      body: {
        code: 'COLDPLAY-27',
        name: 'Coldplay: Spheres',
        venue: 'DY Patil Stadium, Mumbai',
        category: 'CONCERT',
        startsAt: '2027-01-20T14:00:00Z', // the API's own string, byte for byte
        ticketPrice: 1499.5,
      },
    })
  })

  test('a changed start time is sent in UTC with an offset', async () => {
    const fetchMock = await openEdit(stubShellFetch(json(200, page([event()])), json(200, event()), json(200, page([event()]))))

    await userEvent.clear(screen.getByLabelText('Starts at'))
    await userEvent.type(screen.getByLabelText('Starts at'), '2027-01-21T18:00')
    await userEvent.click(screen.getByRole('button', { name: 'Save changes' }))

    await screen.findByRole('status')
    expect(call(fetchMock, 1).body.startsAt).toBe('2027-01-21T12:30:00.000Z')
  })

  test('opening the edit page directly explains where to start', async () => {
    stubShellFetch(json(200, page([])))
    show(ADMIN, '/admin/events/7/edit')

    expect(screen.getByText(/open the event from the events list/i)).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Back to events' })).toHaveAttribute('href', '/')
  })
})

describe('deleting an event', () => {
  test('asks first, then removes the event', async () => {
    const fetchMock = stubShellFetch(json(200, page([event()])), new Response(null, { status: 204 }))
    show()
    const ticket = await card()

    await userEvent.click(within(ticket).getByRole('button', { name: 'Delete' }))
    expect(within(ticket).getByText('Delete Coldplay Live?')).toBeInTheDocument()
    await userEvent.click(within(ticket).getByRole('button', { name: 'Yes, delete' }))

    expect(await screen.findByRole('status')).toHaveTextContent('Deleted Coldplay Live.')
    expect(screen.queryByRole('article', { name: 'Coldplay Live' })).not.toBeInTheDocument()
    expect(call(fetchMock, 1)).toMatchObject({ url: '/api/events/7', method: 'DELETE' })
  })

  test('an event with confirmed bookings stays, and the refusal is shown with its code', async () => {
    stubShellFetch(json(200, page([event()])), problem(409, 'EVENT_HAS_BOOKINGS', 'This event has confirmed bookings, so it cannot be deleted.'))
    show()
    const ticket = await card()

    await userEvent.click(within(ticket).getByRole('button', { name: 'Delete' }))
    await userEvent.click(within(ticket).getByRole('button', { name: 'Yes, delete' }))

    const alert = await within(ticket).findByRole('alert')
    expect(alert).toHaveTextContent('This event has confirmed bookings, so it cannot be deleted.')
    expect(alert).toHaveTextContent('EVENT_HAS_BOOKINGS')
    expect(screen.getByRole('article', { name: 'Coldplay Live' })).toBeInTheDocument()
  })
})

describe('adding seats', () => {
  test.each(['0', '1000001', '2.5'])('rejects %s before calling the server', async (seats) => {
    const fetchMock = stubShellFetch(json(200, page([event()])))
    show()
    const ticket = await card()

    await userEvent.click(within(ticket).getByRole('button', { name: 'Add seats' }))
    await userEvent.type(within(ticket).getByLabelText('Seats to add'), seats)
    await userEvent.click(within(ticket).getByRole('button', { name: 'Add' }))

    expect(within(ticket).getByLabelText('Seats to add')).toHaveAccessibleDescription(/whole number from 1 to 1,000,000/i)
    expect(fetchMock).toHaveBeenCalledTimes(1)
  })

  test('adds the seats and shows the new count', async () => {
    const fetchMock = stubShellFetch(json(200, page([event()])), json(200, event({ seatsAvailable: 170 })))
    show()
    const ticket = await card()

    await userEvent.click(within(ticket).getByRole('button', { name: 'Add seats' }))
    await userEvent.type(within(ticket).getByLabelText('Seats to add'), '50')
    await userEvent.click(within(ticket).getByRole('button', { name: 'Add' }))

    expect(await within(ticket).findByRole('status')).toHaveTextContent('Added 50 seats.')
    expect(ticket).toHaveTextContent('170 seats left')
    expect(call(fetchMock, 1)).toEqual({ url: '/api/events/7/add-seats', method: 'POST', body: { seats: 50 } })
  })

  test('going past the seat cap shows the server message and code', async () => {
    stubShellFetch(json(200, page([event()])), problem(409, 'SEAT_LIMIT_EXCEEDED', 'An event can have at most 1000000 seats, counting booked tickets.'))
    show()
    const ticket = await card()

    await userEvent.click(within(ticket).getByRole('button', { name: 'Add seats' }))
    await userEvent.type(within(ticket).getByLabelText('Seats to add'), '999999')
    await userEvent.click(within(ticket).getByRole('button', { name: 'Add' }))

    expect(await within(ticket).findByRole('alert')).toHaveTextContent('SEAT_LIMIT_EXCEEDED')
  })
})

import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { afterEach, describe, expect, test, vi } from 'vitest'
import App from '../App'
import { AuthProvider } from '../auth/AuthContext'
import { saveSession } from '../auth/session'
import { event, page } from '../test/fixtures'
import { ADMIN, ASHA, json, problem, sessionFor, stubShellFetch } from '../test/utils'

afterEach(() => vi.unstubAllGlobals())

function renderAs(user: typeof ADMIN, route: string) {
  saveSession(sessionFor(user))
  return render(
    <MemoryRouter initialEntries={[route]}>
      <AuthProvider>
        <App />
      </AuthProvider>
    </MemoryRouter>,
  )
}

async function fillValidEvent() {
  await userEvent.type(screen.getByLabelText('Code'), 'COLDPLAY-27')
  await userEvent.type(screen.getByLabelText('Name'), 'Coldplay Live')
  await userEvent.type(screen.getByLabelText('Venue'), 'DY Patil Stadium, Mumbai')
  await userEvent.selectOptions(screen.getByLabelText('Category'), 'CONCERT')
  await userEvent.type(screen.getByLabelText('Starts at'), '2027-01-20T19:30')
  await userEvent.type(screen.getByLabelText('Ticket price (₹)'), '1499.50')
  await userEvent.type(screen.getByLabelText('Seats'), '120')
}

const lastBody = (fetchMock: ReturnType<typeof stubShellFetch>) => JSON.parse(String(fetchMock.mock.calls.at(-1)![1]!.body))

describe('admin controls are hidden from normal users', () => {
  test('an admin sees the New event link; a user does not', async () => {
    stubShellFetch(json(200, page([])))
    const { unmount } = renderAs(ADMIN, '/')
    expect(await screen.findByRole('link', { name: 'New event' })).toBeInTheDocument()
    unmount()

    renderAs(ASHA, '/')
    await screen.findByRole('heading', { name: 'Upcoming events' })
    expect(screen.queryByRole('link', { name: 'New event' })).not.toBeInTheDocument()
  })

  test('a user who opens the admin page directly is sent back to the events', async () => {
    stubShellFetch(json(200, page([])))
    renderAs(ASHA, '/admin/events/new')

    expect(await screen.findByRole('heading', { name: 'Upcoming events' })).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'New event' })).not.toBeInTheDocument()
  })
})

describe('creating an event', () => {
  test('checks every field before calling the server', async () => {
    const fetchMock = stubShellFetch(json(201, event()))
    renderAs(ADMIN, '/admin/events/new')

    await userEvent.type(screen.getByLabelText('Code'), 'bad code!')
    await userEvent.type(screen.getByLabelText('Ticket price (₹)'), '10.125')
    await userEvent.type(screen.getByLabelText('Seats'), '2.5')
    await userEvent.click(screen.getByRole('button', { name: 'Create event' }))

    expect(screen.getByLabelText('Code')).toHaveAccessibleDescription(/3-20 characters/i)
    expect(screen.getByLabelText('Name')).toHaveAccessibleDescription(/enter a name/i)
    expect(screen.getByLabelText('Venue')).toHaveAccessibleDescription(/enter a venue/i)
    expect(screen.getByLabelText('Starts at')).toHaveAccessibleDescription(/choose when/i)
    expect(screen.getByLabelText('Ticket price (₹)')).toHaveAccessibleDescription(/2 decimal places/i)
    expect(screen.getByLabelText('Seats')).toHaveAccessibleDescription(/whole number/i)
    expect(fetchMock).not.toHaveBeenCalled()
  })

  test('sends the start time in UTC with an offset and exact numbers', async () => {
    const fetchMock = stubShellFetch(json(201, event()), json(200, page([event()])))
    renderAs(ADMIN, '/admin/events/new')

    await fillValidEvent()
    await userEvent.click(screen.getByRole('button', { name: 'Create event' }))

    expect(await screen.findByRole('status')).toHaveTextContent('Created Coldplay Live.')
    expect(String(fetchMock.mock.calls[0][0])).toBe('/api/events')
    expect(fetchMock.mock.calls[0][1]!.method).toBe('POST')
    expect(JSON.parse(String(fetchMock.mock.calls[0][1]!.body))).toEqual({
      code: 'COLDPLAY-27',
      name: 'Coldplay Live',
      venue: 'DY Patil Stadium, Mumbai',
      category: 'CONCERT',
      startsAt: '2027-01-20T14:00:00.000Z',
      ticketPrice: 1499.5,
      seatsAvailable: 120,
    })
  })

  test('a code already in use is shown next to the code with the server message and code', async () => {
    const fetchMock = stubShellFetch(
      problem(409, 'EVENT_CODE_TAKEN', 'Another event already uses code COLDPLAY-27.', [
        { field: 'code', message: 'Another event already uses code COLDPLAY-27.' },
      ]),
    )
    renderAs(ADMIN, '/admin/events/new')

    await fillValidEvent()
    await userEvent.click(screen.getByRole('button', { name: 'Create event' }))

    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('EVENT_CODE_TAKEN')
    expect(screen.getByLabelText('Code')).toHaveAccessibleDescription('Another event already uses code COLDPLAY-27.')
    expect(lastBody(fetchMock).code).toBe('COLDPLAY-27')
    expect(screen.getByRole('heading', { name: 'New event' })).toBeInTheDocument()
  })
})

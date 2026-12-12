import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Route } from 'react-router'
import { afterEach, beforeEach, describe, expect, test, vi } from 'vitest'
import { event, page } from '../test/fixtures'
import { ASHA, json, problem, renderApp, sessionFor, stubFetch } from '../test/utils'
import { EventsPage } from './EventsPage'

// Only Date is faked, so "has the event started?" does not depend on when the tests run.
beforeEach(() => {
  vi.useFakeTimers({ toFake: ['Date'] })
  vi.setSystemTime(new Date('2027-01-10T10:00:00Z'))
})
afterEach(() => {
  vi.useRealTimers()
  vi.unstubAllGlobals()
})

const show = () => renderApp(<Route path="/" element={<EventsPage />} />, { session: sessionFor(ASHA) })
const card = (name: string) => screen.findByRole('article', { name })

describe('booking tickets', () => {
  test('Book is disabled with a visible reason when the event is sold out', async () => {
    stubFetch(json(200, page([event({ seatsAvailable: 0 })])))
    show()

    const book = within(await card('Coldplay Live')).getByRole('button', { name: /book/i })
    expect(book).toBeDisabled()
    expect(book).toHaveAccessibleDescription('Sold out')
  })

  test('Book is disabled with a visible reason once the event has started', async () => {
    stubFetch(json(200, page([event({ startsAt: '2027-01-10T09:00:00Z' })])))
    show()

    const book = within(await card('Coldplay Live')).getByRole('button', { name: /book/i })
    expect(book).toBeDisabled()
    expect(book).toHaveAccessibleDescription('Already started')
  })

  test('the quantity stays between 1 and the seats left, and the total is exact', async () => {
    stubFetch(json(200, page([event({ ticketPrice: 0.1, seatsAvailable: 3 })])))
    show()
    const ticket = await card('Coldplay Live')

    await userEvent.click(within(ticket).getByRole('button', { name: 'Book' }))
    const quantity = within(ticket).getByLabelText('Tickets')
    expect(quantity).toHaveValue(1)
    expect(within(ticket).getByRole('button', { name: 'Fewer tickets' })).toBeDisabled()

    await userEvent.click(within(ticket).getByRole('button', { name: 'More tickets' }))
    await userEvent.click(within(ticket).getByRole('button', { name: 'More tickets' }))

    expect(quantity).toHaveValue(3)
    expect(within(ticket).getByRole('button', { name: 'More tickets' })).toBeDisabled()
    expect(within(ticket).getByText('₹0.30')).toBeInTheDocument() // 0.1 * 3 in floating point is 0.30000000000000004
  })

  test('confirming books the tickets and updates the seats left', async () => {
    const fetchMock = stubFetch(
      json(200, page([event()])),
      json(201, { id: 31, tickets: 3, totalPrice: 4498.5, status: 'CONFIRMED' }),
    )
    show()
    const ticket = await card('Coldplay Live')

    await userEvent.click(within(ticket).getByRole('button', { name: 'Book' }))
    await userEvent.clear(within(ticket).getByLabelText('Tickets'))
    await userEvent.type(within(ticket).getByLabelText('Tickets'), '3')
    expect(within(ticket).getByText('₹4,498.50')).toBeInTheDocument()
    await userEvent.click(within(ticket).getByRole('button', { name: 'Confirm booking' }))

    expect(await within(ticket).findByRole('status')).toHaveTextContent('Booked 3 tickets.')
    expect(ticket).toHaveTextContent('117 seats left')
    expect(String(fetchMock.mock.calls[1][0])).toBe('/api/events/7/book')
    expect(JSON.parse(String(fetchMock.mock.calls[1][1]!.body))).toEqual({ tickets: 3 })
  })

  test('booking the last seat confirms the booking and then shows the event as sold out', async () => {
    stubFetch(json(200, page([event({ seatsAvailable: 1 })])), json(201, { id: 32, tickets: 1, status: 'CONFIRMED' }))
    show()
    const ticket = await card('Coldplay Live')

    await userEvent.click(within(ticket).getByRole('button', { name: 'Book' }))
    await userEvent.click(within(ticket).getByRole('button', { name: 'Confirm booking' }))

    expect(await within(ticket).findByRole('status')).toHaveTextContent('Booked 1 ticket.')
    expect(within(ticket).getByRole('button', { name: 'Book' })).toBeDisabled()
    expect(within(ticket).getByRole('button', { name: 'Book' })).toHaveAccessibleDescription('Sold out')
  })

  test('a refusal from the server is shown with its code', async () => {
    stubFetch(
      json(200, page([event({ seatsAvailable: 2 })])),
      problem(409, 'INSUFFICIENT_SEATS', 'Only 1 seats are available for this event.'),
    )
    show()
    const ticket = await card('Coldplay Live')

    await userEvent.click(within(ticket).getByRole('button', { name: 'Book' }))
    await userEvent.click(within(ticket).getByRole('button', { name: 'Confirm booking' }))

    const alert = await within(ticket).findByRole('alert')
    expect(alert).toHaveTextContent('Only 1 seats are available for this event.')
    expect(alert).toHaveTextContent('INSUFFICIENT_SEATS')
  })
})

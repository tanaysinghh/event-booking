import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Route } from 'react-router'
import { afterEach, describe, expect, test, vi } from 'vitest'
import { event, page } from '../test/fixtures'
import { ASHA, json, problem, renderApp, sessionFor, stubFetch } from '../test/utils'
import { EventsPage } from './EventsPage'

afterEach(() => vi.unstubAllGlobals())

const show = () => renderApp(<Route path="/" element={<EventsPage />} />, { session: sessionFor(ASHA) })

const urlOf = (fetchMock: ReturnType<typeof stubFetch>, call = 0) => String(fetchMock.mock.calls[call][0])

describe('events dashboard', () => {
  test('shows a loading state, then each upcoming event as a ticket', async () => {
    const fetchMock = stubFetch(json(200, page([event()])))
    show()

    expect(screen.getByRole('status')).toHaveTextContent(/loading events/i)
    const card = await screen.findByRole('article', { name: 'Coldplay Live' })
    expect(card).toHaveTextContent('COLDPLAY-27')
    expect(card).toHaveTextContent('DY Patil Stadium, Mumbai')
    expect(card).toHaveTextContent(/concert/i)
    expect(card).toHaveTextContent('Wed, 20 Jan, 2027, 7:30 pm') // 14:00 UTC in IST
    expect(card).toHaveTextContent('₹1,499.50')
    expect(card).toHaveTextContent('120 seats left')
    expect(urlOf(fetchMock)).toBe('/api/events?page=0&size=12')
  })

  test('says so when there are no upcoming events', async () => {
    stubFetch(json(200, page([])))
    show()

    expect(await screen.findByText(/no upcoming events/i)).toBeInTheDocument()
  })

  test('shows the server error with its code and can try again', async () => {
    const fetchMock = stubFetch(problem(500, 'INTERNAL_ERROR', 'Something went wrong on our side.'), json(200, page([event()])))
    show()

    const alert = await screen.findByRole('alert')
    expect(alert).toHaveTextContent('Something went wrong on our side.')
    expect(alert).toHaveTextContent('INTERNAL_ERROR')

    await userEvent.click(screen.getByRole('button', { name: 'Try again' }))

    expect(await screen.findByRole('article', { name: 'Coldplay Live' })).toBeInTheDocument()
    expect(fetchMock).toHaveBeenCalledTimes(2)
  })

  test('pages through the list', async () => {
    const fetchMock = stubFetch(
      json(200, page([event()], { totalItems: 13, totalPages: 2 })),
      json(200, page([event({ id: 8, name: 'Jazz Night', code: 'JAZZ-27' })], { page: 1, totalItems: 13, totalPages: 2 })),
    )
    show()

    const paging = await screen.findByRole('navigation', { name: 'Pages' })
    expect(paging).toHaveTextContent('Page 1 of 2')
    expect(within(paging).getByRole('button', { name: 'Previous' })).toBeDisabled()

    await userEvent.click(within(paging).getByRole('button', { name: 'Next' }))

    expect(await screen.findByRole('article', { name: 'Jazz Night' })).toBeInTheDocument()
    expect(urlOf(fetchMock, 1)).toBe('/api/events?page=1&size=12')
    // The bar re-renders with the new page, so look it up again.
    const lastPage = screen.getByRole('navigation', { name: 'Pages' })
    expect(lastPage).toHaveTextContent('Page 2 of 2')
    expect(within(lastPage).getByRole('button', { name: 'Next' })).toBeDisabled()
  })
})

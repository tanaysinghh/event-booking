import { screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Route } from 'react-router'
import { afterEach, describe, expect, test, vi } from 'vitest'
import { event, page } from '../test/fixtures'
import { ASHA, json, renderApp, sessionFor, stubFetch } from '../test/utils'
import { EventsPage } from './EventsPage'

afterEach(() => vi.unstubAllGlobals())

const show = () => renderApp(<Route path="/" element={<EventsPage />} />, { session: sessionFor(ASHA) })

function request(fetchMock: ReturnType<typeof stubFetch>, call: number) {
  const url = new URL(String(fetchMock.mock.calls[call][0]), 'http://localhost')
  return { path: url.pathname, params: Object.fromEntries(url.searchParams) }
}

const search = () => userEvent.click(screen.getByRole('button', { name: 'Search' }))

describe('search and filters', () => {
  test('sends only the filled filters, with a date range covering whole local days', async () => {
    const fetchMock = stubFetch(json(200, page([event()])), json(200, page([event()])))
    show()
    await screen.findByRole('article', { name: 'Coldplay Live' })

    await userEvent.type(screen.getByLabelText('Name'), 'cold')
    await userEvent.selectOptions(screen.getByLabelText('Category'), 'CONCERT')
    await userEvent.type(screen.getByLabelText('From'), '2027-01-15')
    await userEvent.type(screen.getByLabelText('To'), '2027-01-20')
    await userEvent.type(screen.getByLabelText('Min price (₹)'), '500')
    await userEvent.type(screen.getByLabelText('Max price (₹)'), '2000.50')
    await search()

    await screen.findByRole('article', { name: 'Coldplay Live' })
    expect(request(fetchMock, 1)).toEqual({
      path: '/api/events/search',
      params: {
        name: 'cold',
        category: 'CONCERT',
        from: '2027-01-14T18:30:00.000Z', // 15 Jan 00:00 IST
        to: '2027-01-20T18:29:59.999Z', // 20 Jan 23:59:59.999 IST
        minPrice: '500',
        maxPrice: '2000.50',
        page: '0',
        size: '12',
      },
    })
  })

  test('a reversed date or price range is explained and nothing is sent', async () => {
    const fetchMock = stubFetch(json(200, page([event()])))
    show()
    await screen.findByRole('article', { name: 'Coldplay Live' })

    await userEvent.type(screen.getByLabelText('From'), '2027-01-20')
    await userEvent.type(screen.getByLabelText('To'), '2027-01-15')
    await userEvent.type(screen.getByLabelText('Min price (₹)'), '900')
    await userEvent.type(screen.getByLabelText('Max price (₹)'), '100')
    await search()

    expect(screen.getByLabelText('To')).toHaveAccessibleDescription(/on or after/i)
    expect(screen.getByLabelText('Max price (₹)')).toHaveAccessibleDescription(/at least the min price/i)
    expect(fetchMock).toHaveBeenCalledTimes(1)
  })

  test('no matches shows an empty state that can clear the filters', async () => {
    const fetchMock = stubFetch(json(200, page([event()])), json(200, page([])), json(200, page([event()])))
    show()
    await screen.findByRole('article', { name: 'Coldplay Live' })

    await userEvent.type(screen.getByLabelText('Venue'), 'Atlantis')
    await search()

    expect(await screen.findByText(/no events match/i)).toBeInTheDocument()
    await userEvent.click(screen.getByRole('button', { name: 'Clear filters' }))

    await screen.findByRole('article', { name: 'Coldplay Live' })
    expect(request(fetchMock, 2).path).toBe('/api/events')
    expect(screen.getByLabelText('Venue')).toHaveValue('')
  })

  test('paging keeps the active filters', async () => {
    const fetchMock = stubFetch(
      json(200, page([event()])),
      json(200, page([event()], { totalItems: 13, totalPages: 2 })),
      json(200, page([event({ id: 8, name: 'Jazz Night' })], { page: 1, totalItems: 13, totalPages: 2 })),
    )
    show()
    await screen.findByRole('article', { name: 'Coldplay Live' })

    await userEvent.type(screen.getByLabelText('Name'), 'a')
    await search()
    await userEvent.click(await screen.findByRole('button', { name: 'Next' }))

    await screen.findByRole('article', { name: 'Jazz Night' })
    expect(request(fetchMock, 2)).toEqual({ path: '/api/events/search', params: { name: 'a', page: '1', size: '12' } })
  })
})

import { screen, within } from '@testing-library/react'
import { Route } from 'react-router'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { event, page } from '../test/fixtures'
import { ASHA, json, renderApp, sessionFor, stubFetch } from '../test/utils'
import { EventsPage } from './EventsPage'

beforeEach(() => {
  vi.useFakeTimers({ toFake: ['Date'] })
  vi.setSystemTime(new Date('2027-01-10T10:00:00Z'))
})
afterEach(() => {
  vi.useRealTimers()
  vi.unstubAllGlobals()
})

const show = (...events: Parameters<typeof event>[0][]) => {
  stubFetch(json(200, page(events.map((e) => event(e)))))
  renderApp(<Route path="/" element={<EventsPage />} />, { session: sessionFor(ASHA) })
}
const card = (name: string) => screen.findByRole('article', { name })

test('a ticket shows how long until the event starts', async () => {
  show({})
  expect(within(await card('Coldplay Live')).getByText('Starts in 10d 4h')).toBeInTheDocument()
})

test('ten or fewer seats read as scarce', async () => {
  show({ id: 1, name: 'Ten Left', code: 'TEN', seatsAvailable: 10 }, { id: 2, name: 'One Left', code: 'ONE', seatsAvailable: 1 })
  expect(within(await card('Ten Left')).getByText('Only 10 seats left')).toBeInTheDocument()
  expect(within(await card('One Left')).getByText('Only 1 seat left')).toBeInTheDocument()
})

test('more than ten seats read plainly', async () => {
  show({ seatsAvailable: 11 })
  const ticket = await card('Coldplay Live')
  expect(within(ticket).getByText('11 seats left')).toBeInTheDocument()
  expect(within(ticket).queryByText(/^Only/)).not.toBeInTheDocument()
})

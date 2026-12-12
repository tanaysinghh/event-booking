import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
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

const show = () => renderApp(<Route path="/" element={<EventsPage />} />, { session: sessionFor(ASHA) })

test('event titles are level-2 headings under the page title, with no skipped level', async () => {
  stubFetch(json(200, page([event()])))
  show()

  expect(await screen.findByRole('heading', { level: 2, name: 'Coldplay Live' })).toBeInTheDocument()
  expect(screen.getByRole('heading', { level: 1, name: 'Upcoming events' })).toBeInTheDocument()
})

test('a sold-out event says so once, beside its disabled Book button', async () => {
  stubFetch(json(200, page([event({ seatsAvailable: 0 })])))
  show()

  const card = await screen.findByRole('article', { name: 'Coldplay Live' })
  expect(within(card).getAllByText('Sold out')).toHaveLength(1)
  expect(within(card).getByRole('button', { name: 'Book' })).toHaveAccessibleDescription('Sold out')
})

test('on small screens the extra filters sit behind a More filters toggle', async () => {
  stubFetch(json(200, page([event()])))
  show()
  await screen.findByRole('article', { name: 'Coldplay Live' })

  const toggle = screen.getByRole('button', { name: 'More filters' })
  const extra = document.getElementById(toggle.getAttribute('aria-controls')!)!
  expect(toggle).toHaveAttribute('aria-expanded', 'false')
  expect(extra).toContainElement(screen.getByLabelText('Venue'))
  expect(extra).toContainElement(screen.getByLabelText('Max price (₹)'))

  await userEvent.click(toggle)

  expect(toggle).toHaveAttribute('aria-expanded', 'true')
})

import { screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Route } from 'react-router'
import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { booking, event, page } from '../test/fixtures'
import { ASHA, json, problem, renderApp, sessionFor, stubFetch } from '../test/utils'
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

async function bookThree() {
  const ticket = await screen.findByRole('article', { name: 'Coldplay Live' })
  await userEvent.click(within(ticket).getByRole('button', { name: 'Book' }))
  await userEvent.click(within(ticket).getByRole('button', { name: 'More tickets' }))
  await userEvent.click(within(ticket).getByRole('button', { name: 'More tickets' }))
  return ticket
}

test('the picker previews the ticket: Admit N and the exact total', async () => {
  stubFetch(json(200, page([event()])))
  show()
  const ticket = await bookThree()

  const preview = within(ticket).getByTestId('stub-preview')
  expect(preview).toHaveTextContent('Admit 3')
  expect(preview).toHaveTextContent('₹4,498.50')
})

test('opening the picker moves focus to the quantity, not back to the page', async () => {
  stubFetch(json(200, page([event()])))
  show()
  const ticket = await screen.findByRole('article', { name: 'Coldplay Live' })

  await userEvent.click(within(ticket).getByRole('button', { name: 'Book' }))

  expect(within(ticket).getByLabelText('Tickets')).toHaveFocus()
})

test('a successful booking opens a ticket built from the booking response', async () => {
  stubFetch(json(200, page([event()])), json(201, booking({ id: 31, tickets: 3, totalPrice: 4498.5 })))
  show()
  const ticket = await bookThree()
  await userEvent.click(within(ticket).getByRole('button', { name: 'Confirm booking' }))

  const dialog = await screen.findByRole('dialog', { name: 'Coldplay Live' })
  expect(dialog).toHaveAttribute('open')
  expect(dialog).toHaveAccessibleDescription('Booking confirmed')
  for (const text of ['DY Patil Stadium, Mumbai', 'Wed, 20 Jan, 2027, 7:30 pm', '3 tickets', '₹4,498.50', '#31', 'Confirmed']) {
    expect(within(dialog).getByText(text)).toBeInTheDocument()
  }
  expect(within(dialog).getByTestId('barcode')).toHaveAttribute('aria-hidden', 'true')
  expect(within(dialog).getByRole('button', { name: 'Add to wallet' })).toHaveFocus()
})

test('a refused booking opens no ticket', async () => {
  stubFetch(json(200, page([event()])), problem(409, 'INSUFFICIENT_SEATS', 'Only 1 seats are available for this event.'))
  show()
  const ticket = await bookThree()
  await userEvent.click(within(ticket).getByRole('button', { name: 'Confirm booking' }))

  expect(await within(ticket).findByRole('alert')).toHaveTextContent('INSUFFICIENT_SEATS')
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
})

test('Add to wallet closes the ticket, keeps the inline confirmation and returns focus to Book', async () => {
  stubFetch(json(200, page([event()])), json(201, booking()))
  show()
  const ticket = await bookThree()
  await userEvent.click(within(ticket).getByRole('button', { name: 'Confirm booking' }))
  await userEvent.click(await screen.findByRole('button', { name: 'Add to wallet' }))

  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  expect(within(ticket).getByRole('status')).toHaveTextContent('Booked 3 tickets.')
  expect(within(ticket).getByRole('button', { name: 'Book' })).toHaveFocus()
})

test('Escape closes the ticket as well', async () => {
  stubFetch(json(200, page([event()])), json(201, booking()))
  show()
  const ticket = await bookThree()
  await userEvent.click(within(ticket).getByRole('button', { name: 'Confirm booking' }))
  await screen.findByRole('dialog')

  await userEvent.keyboard('{Escape}')

  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  expect(within(ticket).getByRole('button', { name: 'Book' })).toHaveFocus()
})

test('after the last seat, focus lands on the confirmation, since Book is now disabled', async () => {
  stubFetch(json(200, page([event({ seatsAvailable: 1 })])), json(201, booking({ tickets: 1, totalPrice: 1499.5 })))
  show()
  const ticket = await screen.findByRole('article', { name: 'Coldplay Live' })
  await userEvent.click(within(ticket).getByRole('button', { name: 'Book' }))
  await userEvent.click(within(ticket).getByRole('button', { name: 'Confirm booking' }))
  await userEvent.click(await screen.findByRole('button', { name: 'Add to wallet' }))

  expect(within(ticket).getByRole('status')).toHaveFocus()
})

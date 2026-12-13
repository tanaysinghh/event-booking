import { randomBytes } from 'node:crypto'
import { expect, test, type Page } from '@playwright/test'

/**
 * Smoke check of the live demo after a deploy, as a new user and as the demo admin.
 * It assumes the seed data (scripts/seed-demo.mjs) and cleans up after itself: the booking is
 * cancelled and the event it creates is deleted. The throwaway user stays, as no endpoint deletes users.
 */
const ADMIN_EMAIL = process.env.ADMIN_EMAIL ?? ''
const ADMIN_PASSWORD = process.env.ADMIN_PASSWORD ?? ''
const RUN = Date.now().toString(36).toUpperCase().slice(-5)
const user = { name: 'Live Check', email: `live.check.${RUN.toLowerCase()}@example.com`, password: randomBytes(12).toString('hex') }
const card = (page: Page, name: string) => page.getByRole('article', { name })

test.describe.configure({ mode: 'serial' })
test.beforeAll(() => {
  if (!process.env.LIVE_URL || !ADMIN_EMAIL || !ADMIN_PASSWORD) throw new Error('set LIVE_URL, ADMIN_EMAIL and ADMIN_PASSWORD')
})

async function logIn(page: Page, email: string, password: string) {
  await page.goto('/login')
  await page.getByLabel('Email').fill(email)
  await page.getByLabel('Password').fill(password)
  await page.getByRole('button', { name: 'Log in' }).click()
  await expect(page.getByRole('heading', { name: 'Upcoming events' })).toBeVisible()
}

test('a new user registers, logs in, searches, books and cancels', async ({ page }) => {
  await page.goto('/register')
  await page.getByLabel('Name').fill(user.name)
  await page.getByLabel('Email').fill(user.email)
  await page.getByLabel('Password').fill(user.password)
  await page.getByRole('button', { name: 'Create account' }).click()
  await expect(page.getByRole('heading', { name: 'Upcoming events' })).toBeVisible()
  await page.getByRole('button', { name: 'Log out' }).click()
  await logIn(page, user.email, user.password)

  await page.getByLabel('Name').first().fill('monsoon')
  await page.getByRole('button', { name: 'Search' }).click()
  await expect(card(page, 'Monsoon Beats Open Air')).toBeVisible()
  await expect(page.getByRole('article')).toHaveCount(1)
  await page.getByRole('button', { name: 'Clear filters' }).click()
  await expect(card(page, 'Hamlet in Hindustani').getByRole('button', { name: 'Book' })).toBeDisabled() // sold out

  const chess = card(page, 'Chennai Rapid Chess Open')
  await chess.getByRole('button', { name: 'Book' }).click()
  await chess.getByRole('button', { name: 'Confirm booking' }).click()
  const ticket = page.getByRole('dialog', { name: 'Chennai Rapid Chess Open' })
  await expect(ticket).toContainText('Confirmed')
  await ticket.getByRole('button', { name: 'Add to wallet' }).click()
  await expect(ticket).toBeHidden()
  await expect(chess.getByRole('status')).toHaveText('Booked 1 ticket.')

  await page.goto('/bookings') // a deep link, loaded fresh from the server
  const booking = card(page, 'Chennai Rapid Chess Open')
  await expect(booking).toContainText('Confirmed')
  await booking.getByRole('button', { name: 'Cancel booking' }).click()
  await booking.getByRole('button', { name: 'Yes, cancel' }).click()
  await expect(booking).toContainText('Cancelled')
})

test('the admin creates, edits, adds seats, deletes, and is refused a delete', async ({ page }) => {
  const name = `Live Check ${RUN}`
  await logIn(page, ADMIN_EMAIL, ADMIN_PASSWORD)
  await page.getByRole('link', { name: 'New event' }).click()
  await expect(page.getByRole('heading', { name: 'New event' })).toBeVisible()
  await page.getByLabel('Code').fill(`LIVE-${RUN}`)
  await page.getByLabel('Category').selectOption('OTHER')
  await page.getByLabel('Name').fill(name)
  await page.getByLabel('Venue').fill('Smoke Test Hall')
  const d = new Date(Date.now() + 200 * 86_400_000)
  const pad = (n: number) => String(n).padStart(2, '0')
  await page.getByLabel('Starts at').fill(`${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T18:00`)
  await page.getByLabel('Ticket price (₹)').fill('100')
  await page.getByLabel('Seats').fill('5')
  await page.getByRole('button', { name: 'Create event' }).click()
  await expect(page.getByText(`Created ${name}.`)).toBeVisible()

  await page.reload()
  await card(page, name).getByRole('link', { name: `Edit ${name}` }).click()
  await expect(page.getByRole('heading', { name: 'Edit event' })).toBeVisible()
  await page.getByLabel('Name').fill(`${name} (edited)`)
  await page.getByRole('button', { name: 'Save changes' }).click()
  await expect(page.getByText(`Saved ${name} (edited).`)).toBeVisible()

  const edited = card(page, `${name} (edited)`)
  await edited.getByRole('button', { name: 'Add seats' }).click()
  await edited.getByLabel('Seats to add').fill('10')
  await edited.getByRole('button', { name: 'Add' }).click()
  await expect(edited).toContainText('15 seats left')

  await edited.getByRole('button', { name: 'Delete' }).click()
  await edited.getByRole('button', { name: 'Yes, delete' }).click()
  await expect(page.getByText(`Deleted ${name} (edited).`)).toBeVisible()

  const key = card(page, 'Monsoon Beats Open Air') // holds the seed user's booking
  await key.getByRole('button', { name: 'Delete' }).click()
  await key.getByRole('button', { name: 'Yes, delete' }).click()
  await expect(key.getByRole('alert')).toContainText('EVENT_HAS_BOOKINGS')
})

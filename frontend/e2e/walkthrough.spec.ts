import { expect, test, type Browser, type Page } from '@playwright/test'

/**
 * Step 4c walkthrough against the running app, as a normal user and as the configured admin.
 * Admin credentials come from the environment (backend/.env); they are never written anywhere.
 */
const ADMIN_EMAIL = process.env.ADMIN_EMAIL ?? ''
const ADMIN_PASSWORD = process.env.ADMIN_PASSWORD ?? ''
const RUN = Date.now().toString(36).toUpperCase().slice(-4) // keeps event codes unique across runs
const SHOTS = '../docs/screenshots'

// In CI a missing admin login must fail the run, never silently skip it; locally the tests skip.
if (process.env.CI && (!ADMIN_EMAIL || !ADMIN_PASSWORD)) {
  throw new Error('ADMIN_EMAIL and ADMIN_PASSWORD must be set in CI for the walkthrough')
}

/** A local datetime-local value `days` from today at hh:mm, so the events are always in the future. */
function daysFromNow(days: number, hh: number, mm: number): string {
  const d = new Date()
  d.setDate(d.getDate() + days)
  d.setHours(hh, mm, 0, 0)
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`
}

const user = { name: 'Priya Sharma', email: `priya.${RUN.toLowerCase()}@example.com`, password: 'front-row-seat' }
const events = {
  festival: { code: `SUNBURN-${RUN}`, name: 'Sunburn Arena', venue: 'NSCI Dome, Mumbai', category: 'CONCERT', startsAt: daysFromNow(60, 19, 30), price: '2499', seats: '3' },
  indie: { code: `INDIE-${RUN}`, name: 'Indie Night at antiSOCIAL', venue: 'antiSOCIAL, Khar', category: 'CONCERT', startsAt: daysFromNow(66, 21, 0), price: '799.50', seats: '1' },
  summit: { code: `DEVSUMMIT-${RUN}`, name: 'Bengaluru Dev Summit', venue: 'KTPO, Whitefield', category: 'CONFERENCE', startsAt: daysFromNow(79, 9, 30), price: '4999', seats: '250' },
  chess: { code: `CHESS-${RUN}`, name: 'City Chess Open', venue: 'Bal Gandharva, Pune', category: 'OTHER', startsAt: daysFromNow(86, 10, 0), price: '0', seats: '40' },
}

test.describe.configure({ mode: 'serial' })

async function logIn(page: Page, email: string, password: string) {
  await page.goto('/login')
  await page.getByLabel('Email').fill(email)
  await page.getByLabel('Password').fill(password)
  await page.getByRole('button', { name: 'Log in' }).click()
  await expect(page.getByRole('heading', { name: 'Upcoming events' })).toBeVisible()
}

async function asAdmin(browser: Browser) {
  const page = await (await browser.newContext()).newPage()
  await logIn(page, ADMIN_EMAIL, ADMIN_PASSWORD)
  return page
}

const card = (page: Page, name: string) => page.getByRole('article', { name })

test('walkthrough as a user and an admin', async ({ browser, page }) => {
  test.skip(!ADMIN_EMAIL || !ADMIN_PASSWORD, 'load backend/.env into the environment first')

  // Register
  await page.goto('/register')
  await page.getByLabel('Name').fill(user.name)
  await page.getByLabel('Email').fill(user.email)
  await page.getByLabel('Password').fill(user.password)
  await page.screenshot({ path: `${SHOTS}/register.png`, fullPage: true, animations: 'disabled' })
  await page.getByRole('button', { name: 'Create account' }).click()
  await expect(page.getByRole('heading', { name: 'Upcoming events' })).toBeVisible()

  // Wrong password stays on the form with the server's message and code
  await page.getByRole('button', { name: 'Log out' }).click()
  await page.getByLabel('Email').fill(user.email)
  await page.getByLabel('Password').fill('not-my-password')
  await page.getByRole('button', { name: 'Log in' }).click()
  await expect(page.getByRole('alert')).toContainText('INVALID_CREDENTIALS')
  await page.screenshot({ path: `${SHOTS}/login-wrong-password.png`, fullPage: true, animations: 'disabled' })
  await logIn(page, user.email, user.password)

  // Admin creates events
  const admin = await asAdmin(browser)
  for (const e of Object.values(events)) {
    await admin.getByRole('link', { name: 'New event' }).click()
    await expect(admin.getByRole('heading', { name: 'New event' })).toBeVisible()
    await admin.getByLabel('Code').fill(e.code)
    await admin.getByLabel('Category').selectOption(e.category)
    await admin.getByLabel('Name').fill(e.name)
    await admin.getByLabel('Venue').fill(e.venue)
    await admin.getByLabel('Starts at').fill(e.startsAt)
    await admin.getByLabel('Ticket price (₹)').fill(e.price)
    await admin.getByLabel('Seats').fill(e.seats)
    if (e === events.summit) await admin.screenshot({ path: `${SHOTS}/admin-new-event.png`, fullPage: true, animations: 'disabled' })
    await admin.getByRole('button', { name: 'Create event' }).click()
    await expect(admin.getByText(`Created ${e.name}.`)).toBeVisible()
  }

  // User searches
  await page.reload()
  await page.getByLabel('Name').first().fill('sunburn')
  await page.getByRole('button', { name: 'Search' }).click()
  await expect(card(page, 'Sunburn Arena')).toBeVisible()
  await expect(page.getByRole('article')).toHaveCount(1)
  await page.screenshot({ path: `${SHOTS}/search.png`, fullPage: true, animations: 'disabled' })
  await page.getByRole('button', { name: 'Clear filters' }).click()
  await expect(card(page, 'City Chess Open')).toBeVisible()

  // User books two of the three festival seats
  const festival = card(page, 'Sunburn Arena')
  await festival.getByRole('button', { name: 'Book' }).click()
  await festival.getByRole('button', { name: 'More tickets' }).click()
  await expect(festival).toContainText('₹4,998.00')
  await festival.screenshot({ path: `${SHOTS}/book-picker.png`, animations: 'disabled' })
  await festival.getByRole('button', { name: 'Confirm booking' }).click()
  // The booking opens a ticket; it stays until closed, then the wallet counts it
  const ticket = page.getByRole('dialog', { name: 'Sunburn Arena' })
  await expect(ticket).toContainText('Admit 2')
  await expect(ticket).toContainText('₹4,998.00')
  await expect(ticket).toContainText('Confirmed')
  await page.screenshot({ path: `${SHOTS}/ticket-dialog.png`, animations: 'disabled' })
  await ticket.getByRole('button', { name: 'Add to wallet' }).click()
  await expect(ticket).toBeHidden()
  await expect(festival.getByRole('button', { name: 'Book' })).toBeFocused()
  await expect(page.getByRole('link', { name: 'My bookings' })).toHaveAccessibleDescription('1 upcoming booking')
  await expect(festival.getByRole('status')).toHaveText('Booked 2 tickets.')
  await expect(festival).toContainText('1 seat left')

  // The single indie seat sells out
  const indie = card(page, 'Indie Night at antiSOCIAL')
  await indie.getByRole('button', { name: 'Book' }).click()
  await indie.getByRole('button', { name: 'Confirm booking' }).click()
  await expect(page.getByRole('dialog', { name: 'Indie Night at antiSOCIAL' })).toBeVisible()
  await page.keyboard.press('Escape') // Escape closes the ticket too
  await expect(page.getByRole('dialog')).toBeHidden()
  await expect(page.getByRole('link', { name: 'My bookings' })).toHaveAccessibleDescription('2 upcoming bookings')
  await expect(indie).toContainText('Sold out')
  await expect(indie.getByRole('button', { name: 'Book' })).toBeDisabled()
  await page.screenshot({ path: `${SHOTS}/events-user.png`, fullPage: true, animations: 'disabled' })

  // My Bookings, then cancel the festival booking
  await page.getByRole('link', { name: 'My bookings' }).click()
  const booking = card(page, 'Sunburn Arena')
  await expect(booking).toContainText('Confirmed')
  await page.screenshot({ path: `${SHOTS}/my-bookings.png`, fullPage: true, animations: 'disabled' })
  await booking.getByRole('button', { name: 'Cancel booking' }).click()
  await booking.getByRole('button', { name: 'Yes, cancel' }).click()
  await expect(booking.getByRole('status')).toContainText('Booking cancelled')
  await expect(booking).toContainText('Cancelled')
  await page.screenshot({ path: `${SHOTS}/my-bookings-cancelled.png`, fullPage: true, animations: 'disabled' })

  // Admin edits, adds seats, and tries both deletes
  await admin.reload()
  await card(admin, 'Sunburn Arena').getByRole('link', { name: 'Edit Sunburn Arena' }).click()
  // Wait for the form: the events page also has a Name field (the search panel).
  await expect(admin.getByRole('heading', { name: 'Edit event' })).toBeVisible()
  await admin.getByLabel('Name').fill('Sunburn Arena: Night Two')
  await admin.screenshot({ path: `${SHOTS}/admin-edit-event.png`, fullPage: true, animations: 'disabled' })
  await admin.getByRole('button', { name: 'Save changes' }).click()
  await expect(admin.getByText('Saved Sunburn Arena: Night Two.')).toBeVisible()

  const renamed = card(admin, 'Sunburn Arena: Night Two')
  await renamed.getByRole('button', { name: 'Add seats' }).click()
  await renamed.getByLabel('Seats to add').fill('50')
  await renamed.getByRole('button', { name: 'Add' }).click()
  await expect(renamed.getByRole('status')).toHaveText('Added 50 seats.')
  await expect(renamed).toContainText('53 seats left') // 1 left + 2 returned by the cancel + 50

  const booked = card(admin, 'Indie Night at antiSOCIAL')
  await booked.getByRole('button', { name: 'Delete' }).click()
  await booked.getByRole('button', { name: 'Yes, delete' }).click()
  await expect(booked.getByRole('alert')).toContainText('EVENT_HAS_BOOKINGS')
  await booked.screenshot({ path: `${SHOTS}/admin-delete-refused.png`, animations: 'disabled' })

  const unbooked = card(admin, 'City Chess Open')
  await unbooked.getByRole('button', { name: 'Delete' }).click()
  await unbooked.getByRole('button', { name: 'Yes, delete' }).click()
  await expect(admin.getByText('Deleted City Chess Open.')).toBeVisible()
  await expect(card(admin, 'City Chess Open')).toHaveCount(0)
  await admin.screenshot({ path: `${SHOTS}/events-admin.png`, fullPage: true, animations: 'disabled' })
})

for (const width of [360, 768, 1280]) {
  test(`every screen at ${width} px`, async ({ browser }) => {
    test.skip(!ADMIN_EMAIL || !ADMIN_PASSWORD, 'load backend/.env into the environment first')
    const context = await browser.newContext({ viewport: { width, height: 900 } })
    const page = await context.newPage()
    // Capture settled screens only: no loading message left, and animations run to their end state.
    const settled = (p: Page) => expect(p.getByText(/^Loading/)).toHaveCount(0)
    const shot = async (name: string) => {
      await settled(page)
      await page.screenshot({ path: `${SHOTS}/${width}-${name}.png`, fullPage: true, animations: 'disabled' })
    }

    await page.goto('/login')
    await shot('login')
    await page.goto('/register')
    await shot('register')
    await logIn(page, user.email, user.password)
    await shot('events')

    // The header stays on screen while the page scrolls, and never covers the element with keyboard focus.
    for (const key of [...Array(30).fill('Tab'), ...Array(30).fill('Shift+Tab')]) {
      await page.keyboard.press(key)
      const at = await page.evaluate(() => {
        const header = document.querySelector('header')!.getBoundingClientRect()
        const focused = document.activeElement as HTMLElement
        const box = focused.getBoundingClientRect()
        // What a sighted user sees just inside the top edge of the focused element.
        const seen = document.elementFromPoint(box.left + box.width / 2, Math.max(box.top + 2, 0))
        return {
          label: focused.textContent?.trim().slice(0, 30) || focused.getAttribute('aria-label') || focused.tagName,
          headerTop: header.top,
          coveredByHeader: focused !== document.body && !focused.closest('header') && !!seen?.closest('header'),
        }
      })
      expect(at.headerTop, `header after ${key} to ${at.label}`).toBe(0)
      expect(at.coveredByHeader, `${at.label} hidden under the header`).toBe(false)
    }
    await page.getByRole('link', { name: 'My bookings' }).click()
    await expect(page.getByRole('heading', { name: 'My bookings' })).toBeVisible()
    await shot('my-bookings')

    const admin = await (await browser.newContext({ viewport: { width, height: 900 } })).newPage()
    await logIn(admin, ADMIN_EMAIL, ADMIN_PASSWORD)
    await settled(admin)
    await admin.screenshot({ path: `${SHOTS}/${width}-events-admin.png`, fullPage: true, animations: 'disabled' })
    await admin.getByRole('link', { name: 'New event' }).click()
    await expect(admin.getByRole('heading', { name: 'New event' })).toBeVisible()
    await admin.screenshot({ path: `${SHOTS}/${width}-admin-new-event.png`, fullPage: true, animations: 'disabled' })

    // No form control may spill out of its form (Chromium gives date inputs a minimum width).
    await page.goto('/')
    const moreFilters = page.getByRole('button', { name: 'More filters' })
    if (await moreFilters.isVisible()) await moreFilters.click()
    const spills = await page.evaluate(() =>
      [...document.querySelectorAll('form input, form select')].filter((el) => {
        const box = el.getBoundingClientRect()
        const form = el.closest('form')!.getBoundingClientRect()
        return box.width > 0 && (box.left < form.left - 0.5 || box.right > form.right + 0.5)
      }).length,
    )
    expect(spills).toBe(0)

    // Nothing may scroll sideways at this width.
    for (const p of [page, admin]) {
      const overflow = await p.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth)
      expect(overflow).toBeLessThanOrEqual(0)
    }
  })
}

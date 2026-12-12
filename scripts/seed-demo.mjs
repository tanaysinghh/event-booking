// Seeds the live demo through the public API. Safe to re-run: existing events and bookings are reused.
//
//   BASE_URL            e.g. https://event-booking.example.app (no trailing slash)
//   ADMIN_EMAIL         the demo admin created by the API's startup bootstrap
//   ADMIN_PASSWORD
//   SEED_USER_EMAIL     a separate user that holds one booking on each key event,
//   SEED_USER_PASSWORD  so the public admin cannot delete them (E12). Keep this password private.
//
// Usage: node scripts/seed-demo.mjs   (Node 18 or later; no dependencies)

const env = (name) => {
  const value = process.env[name]
  if (!value) throw new Error(`${name} must be set`)
  return value
}
const BASE_URL = env('BASE_URL').replace(/\/$/, '')

/** A start time `days` from today at hh:mm India time, written with its +05:30 offset. */
function startsAt(days, hh, mm) {
  const day = new Date(Date.now() + days * 86_400_000).toLocaleDateString('en-CA', { timeZone: 'Asia/Kolkata' })
  return `${day}T${String(hh).padStart(2, '0')}:${String(mm).padStart(2, '0')}:00+05:30`
}

// key: the seed user books one ticket, so the event cannot be deleted. soldOut: the seed user books every seat.
const EVENTS = [
  { code: 'MONSOON-BEATS', name: 'Monsoon Beats Open Air', venue: 'Mahalaxmi Racecourse, Mumbai', category: 'CONCERT', startsAt: startsAt(45, 18, 30), ticketPrice: 1999, seatsAvailable: 500, key: true },
  { code: 'BLR-DEVCONF', name: 'Bengaluru Developer Conference', venue: 'BIEC, Bengaluru', category: 'CONFERENCE', startsAt: startsAt(60, 9, 30), ticketPrice: 3499, seatsAvailable: 300, key: true },
  { code: 'PUNE-T20-FINAL', name: 'Pune Corporate T20 Final', venue: 'MCA Stadium, Pune', category: 'SPORTS', startsAt: startsAt(75, 19, 0), ticketPrice: 499, seatsAvailable: 2000, key: true },
  { code: 'HAMLET-DELHI', name: 'Hamlet in Hindustani', venue: 'Kamani Auditorium, New Delhi', category: 'THEATRE', startsAt: startsAt(90, 19, 30), ticketPrice: 750, seatsAvailable: 2, soldOut: true },
  { code: 'HOOGHLY-JAZZ', name: 'Jazz by the Hooghly', venue: 'Prinsep Ghat, Kolkata', category: 'CONCERT', startsAt: startsAt(105, 20, 0), ticketPrice: 1200.5, seatsAvailable: 150, key: true },
  { code: 'CHENNAI-RAPID', name: 'Chennai Rapid Chess Open', venue: 'Nehru Indoor Stadium, Chennai', category: 'OTHER', startsAt: startsAt(120, 10, 0), ticketPrice: 0, seatsAvailable: 64 },
]

async function api(method, path, { token, body } = {}) {
  const res = await fetch(`${BASE_URL}${path}`, {
    method,
    headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
    body: body === undefined ? undefined : JSON.stringify(body),
  })
  const text = await res.text()
  const json = text ? JSON.parse(text) : null
  return { status: res.status, json }
}

async function login(email, password) {
  const res = await api('POST', '/api/auth/login', { body: { email, password } })
  if (res.status !== 200) throw new Error(`login failed for ${email}: ${res.status} ${res.json?.code ?? ''}`)
  return res.json.token
}

async function seedUserToken() {
  const email = env('SEED_USER_EMAIL')
  const password = env('SEED_USER_PASSWORD')
  const res = await api('POST', '/api/auth/register', { body: { name: 'Demo Seed User', email, password } })
  if (res.status === 201) return res.json.token
  if (res.json?.code !== 'EMAIL_ALREADY_REGISTERED') throw new Error(`register failed: ${res.status} ${res.json?.code ?? ''}`)
  return login(email, password)
}

async function findLiveEvent(token, code, name) {
  const res = await api('GET', `/api/events/search?name=${encodeURIComponent(name)}&size=100`, { token })
  return res.json?.items?.find((e) => e.code === code)
}

async function ensureEvent(adminToken, { key, soldOut, ...event }) {
  const created = await api('POST', '/api/events', { token: adminToken, body: event })
  if (created.status === 201) return { event: created.json, isNew: true }
  if (created.json?.code !== 'EVENT_CODE_TAKEN') throw new Error(`create ${event.code} failed: ${created.status} ${created.json?.code ?? ''}`)
  const existing = await findLiveEvent(adminToken, event.code, event.name)
  if (!existing) throw new Error(`${event.code} exists but is not upcoming or was renamed; edit or delete it first`)
  return { event: existing, isNew: false }
}

async function main() {
  const adminToken = await login(env('ADMIN_EMAIL'), env('ADMIN_PASSWORD'))
  const userToken = await seedUserToken()
  const mine = (await api('GET', '/api/bookings/me', { token: userToken })).json
  const confirmedEventIds = new Set(mine.filter((b) => b.status === 'CONFIRMED').map((b) => b.event.id))

  for (const spec of EVENTS) {
    const { event, isNew } = await ensureEvent(adminToken, spec)
    let note = isNew ? 'created' : 'exists'
    const tickets = spec.soldOut ? event.seatsAvailable : spec.key && !confirmedEventIds.has(event.id) ? 1 : 0
    if (tickets > 0) {
      const booked = await api('POST', `/api/events/${event.id}/book`, { token: userToken, body: { tickets } })
      if (booked.status !== 201) throw new Error(`booking ${spec.code} failed: ${booked.status} ${booked.json?.code ?? ''}`)
      note += `, booked ${tickets}`
    }
    console.log(`${spec.code.padEnd(16)} ${note}`)
  }
}

main().catch((err) => {
  console.error(err.message)
  process.exit(1)
})

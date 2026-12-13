// The API needs an explicit offset on every time it receives (D-08); toISOString always ends in Z.

/** A `datetime-local` value ("2027-01-20T19:30") is local wall time; send it as UTC. */
export const toApiDateTime = (local: string): string => new Date(local).toISOString()

/** A `date` value ("2027-01-20") as the first instant of that local day. */
export const startOfDayForApi = (date: string): string => new Date(`${date}T00:00:00`).toISOString()

/** A `date` value as the last instant of that local day, so a "to" filter includes the whole day. */
export const endOfDayForApi = (date: string): string => new Date(`${date}T23:59:59.999`).toISOString()

/** An API instant as a `datetime-local` value in the browser's zone. */
export function toLocalInputValue(iso: string): string {
  const d = new Date(iso)
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`
}

const dateTime = new Intl.DateTimeFormat('en-IN', {
  weekday: 'short',
  day: 'numeric',
  month: 'short',
  year: 'numeric',
  hour: 'numeric',
  minute: '2-digit',
})
const part = (options: Intl.DateTimeFormatOptions) => new Intl.DateTimeFormat('en-IN', options)
const weekday = part({ weekday: 'short' })
const day = part({ day: 'numeric' })
const month = part({ month: 'short' })

/** "Wed, 20 Jan, 2027, 7:30 pm" in the browser's zone. */
export const formatDateTime = (iso: string): string => dateTime.format(new Date(iso))

/** The pieces printed on a ticket's date stub. */
export function dateStub(iso: string) {
  const d = new Date(iso)
  return { weekday: weekday.format(d), day: day.format(d), month: month.format(d) }
}

/** "Starts in 3d 4h" until the event starts; null once it has. */
export function startsIn(iso: string, now: Date): string | null {
  const ms = new Date(iso).getTime() - now.getTime()
  if (ms <= 0) return null
  const minutes = Math.floor(ms / 60_000)
  const days = Math.floor(minutes / 1440)
  const hours = Math.floor((minutes % 1440) / 60)
  if (days > 0) return `Starts in ${days}d ${hours}h`
  if (hours > 0) return `Starts in ${hours}h ${minutes % 60}m`
  return minutes > 0 ? `Starts in ${minutes}m` : 'Starts in under a minute'
}

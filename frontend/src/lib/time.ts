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

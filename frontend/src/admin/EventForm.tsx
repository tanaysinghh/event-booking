import { useState, type FormEvent } from 'react'
import { ApiError } from '../api/client'
import type { EventInput } from '../api/events'
import { CATEGORIES, type Event } from '../api/types'
import { ErrorNotice } from '../components/ErrorNotice'
import { Field } from '../components/Field'
import { SelectField } from '../components/SelectField'
import { toApiDateTime, toLocalInputValue } from '../lib/time'

type Values = { code: string; name: string; venue: string; category: string; startsAt: string; ticketPrice: string; seatsAvailable: string }
type Errors = Partial<Record<keyof Values, string>>

const MAX = 1_000_000

/** Mirrors SPEC E2 so mistakes are caught before a round trip; the server re-checks everything. */
function validate(v: Values, withSeats: boolean): Errors {
  const errors: Errors = {}
  if (!/^[A-Z0-9-]{3,20}$/.test(v.code.trim().toUpperCase())) errors.code = 'Use 3-20 characters: A-Z, 0-9 and -.'
  if (!v.name.trim()) errors.name = 'Enter a name.'
  if (!v.venue.trim()) errors.venue = 'Enter a venue.'
  if (!v.category) errors.category = 'Choose a category.'
  if (!v.startsAt) errors.startsAt = 'Choose when the event starts.'
  if (!/^\d{1,7}(\.\d{1,2})?$/.test(v.ticketPrice.trim()) || Number(v.ticketPrice) > MAX)
    errors.ticketPrice = 'Enter a price from 0 to 1,000,000 with at most 2 decimal places.'
  if (withSeats && (!/^\d{1,7}$/.test(v.seatsAvailable.trim()) || Number(v.seatsAvailable) > MAX))
    errors.seatsAvailable = 'Enter a whole number from 0 to 1,000,000.'
  return errors
}

type Props = {
  /** Present when editing; seats are then managed with Add seats, never by the form (E7). */
  initial?: Event
  submitLabel: string
  onSubmit: (input: EventInput) => Promise<void>
}

export function EventForm({ initial, submitLabel, onSubmit }: Props) {
  const editing = initial !== undefined
  const [values, setValues] = useState<Values>({
    code: initial?.code ?? '',
    name: initial?.name ?? '',
    venue: initial?.venue ?? '',
    category: initial?.category ?? '',
    startsAt: initial ? toLocalInputValue(initial.startsAt) : '',
    ticketPrice: initial ? String(initial.ticketPrice) : '',
    seatsAvailable: '',
  })
  const [startsAtChanged, setStartsAtChanged] = useState(false)
  const [errors, setErrors] = useState<Errors>({})
  const [failure, setFailure] = useState<unknown>(null)
  const [busy, setBusy] = useState(false)

  const set = (key: keyof Values) => (e: { target: { value: string } }) => {
    if (key === 'startsAt') setStartsAtChanged(true)
    setValues((v) => ({ ...v, [key]: e.target.value }))
  }

  async function submit(event: FormEvent) {
    event.preventDefault()
    const found = validate(values, !editing)
    setErrors(found)
    setFailure(null)
    if (Object.keys(found).length) return
    const input: EventInput = {
      code: values.code.trim().toUpperCase(),
      name: values.name.trim(),
      venue: values.venue.trim(),
      category: values.category,
      // An untouched start is sent exactly as the API gave it, so it is never treated as a change (E7, D-20).
      startsAt: editing && !startsAtChanged ? initial.startsAt : toApiDateTime(values.startsAt),
      ticketPrice: Number(values.ticketPrice),
    }
    if (!editing) input.seatsAvailable = Number(values.seatsAvailable)
    setBusy(true)
    try {
      await onSubmit(input)
    } catch (error) {
      setFailure(error)
      if (error instanceof ApiError) setErrors(error.fieldErrors as Errors)
    } finally {
      setBusy(false)
    }
  }

  return (
    <form onSubmit={submit} noValidate className="grid gap-4 sm:grid-cols-2">
      <Field label="Code" value={values.code} onChange={set('code')} error={errors.code} autoCapitalize="characters" />
      <SelectField label="Category" value={values.category} onChange={set('category')} error={errors.category}>
        <option value="">Choose…</option>
        {CATEGORIES.map((c) => (
          <option key={c} value={c}>
            {c.charAt(0) + c.slice(1).toLowerCase()}
          </option>
        ))}
      </SelectField>
      <Field label="Name" value={values.name} onChange={set('name')} error={errors.name} className="sm:col-span-2" />
      <Field label="Venue" value={values.venue} onChange={set('venue')} error={errors.venue} className="sm:col-span-2" />
      <Field label="Starts at" type="datetime-local" value={values.startsAt} onChange={set('startsAt')} error={errors.startsAt} />
      <Field label="Ticket price (₹)" inputMode="decimal" value={values.ticketPrice} onChange={set('ticketPrice')} error={errors.ticketPrice} />
      {!editing && <Field label="Seats" inputMode="numeric" value={values.seatsAvailable} onChange={set('seatsAvailable')} error={errors.seatsAvailable} />}
      <div className="sm:col-span-2">
        <ErrorNotice error={failure} />
      </div>
      <div className="sm:col-span-2">
        <button type="submit" className="btn-primary" disabled={busy}>
          {busy ? 'Saving…' : submitLabel}
        </button>
      </div>
    </form>
  )
}

import { MagnifyingGlass } from '@phosphor-icons/react'
import { useId, useState, type FormEvent } from 'react'
import type { SearchCriteria } from '../api/events'
import { CATEGORIES } from '../api/types'
import { Field } from '../components/Field'
import { SelectField } from '../components/SelectField'
import { endOfDayForApi, startOfDayForApi } from '../lib/time'

type Values = { name: string; venue: string; category: string; from: string; to: string; minPrice: string; maxPrice: string }
const EMPTY: Values = { name: '', venue: '', category: '', from: '', to: '', minPrice: '', maxPrice: '' }
const PRICE = /^\d{1,7}(\.\d{1,2})?$/

function validate(v: Values) {
  const errors: Partial<Record<keyof Values, string>> = {}
  if (v.minPrice && !PRICE.test(v.minPrice)) errors.minPrice = 'Use a number with at most 2 decimals.'
  if (v.maxPrice && !PRICE.test(v.maxPrice)) errors.maxPrice = 'Use a number with at most 2 decimals.'
  if (v.from && v.to && v.to < v.from) errors.to = 'Choose a date on or after the From date.'
  if (!errors.minPrice && !errors.maxPrice && v.minPrice && v.maxPrice && Number(v.maxPrice) < Number(v.minPrice))
    errors.maxPrice = 'Must be at least the min price.'
  return errors
}

/** Dates cover whole local days: From starts at midnight, To ends at 23:59:59.999 (D-20). */
function toCriteria(v: Values): SearchCriteria {
  const criteria: SearchCriteria = {}
  if (v.name.trim()) criteria.name = v.name.trim()
  if (v.venue.trim()) criteria.venue = v.venue.trim()
  if (v.category) criteria.category = v.category
  if (v.from) criteria.from = startOfDayForApi(v.from)
  if (v.to) criteria.to = endOfDayForApi(v.to)
  if (v.minPrice) criteria.minPrice = v.minPrice
  if (v.maxPrice) criteria.maxPrice = v.maxPrice
  return criteria
}

type Props = { active: boolean; onSearch: (criteria: SearchCriteria) => void; onClear: () => void }

export function SearchPanel({ active, onSearch, onClear }: Props) {
  const [values, setValues] = useState<Values>(EMPTY)
  const [errors, setErrors] = useState<Partial<Record<keyof Values, string>>>({})
  const [showMore, setShowMore] = useState(false)
  const extraId = useId()
  // Keep the extra filters open on a phone whenever one of them is in use or has an error.
  const extraInUse = (['venue', 'category', 'from', 'to', 'minPrice', 'maxPrice'] as const).some((k) => values[k] || errors[k])
  const extraOpen = showMore || extraInUse
  const set = (key: keyof Values) => (e: { target: { value: string } }) => setValues((v) => ({ ...v, [key]: e.target.value }))

  function submit(event: FormEvent) {
    event.preventDefault()
    const found = validate(values)
    setErrors(found)
    if (Object.keys(found).length === 0) onSearch(toCriteria(values))
  }

  return (
    <form role="search" aria-label="Find events" onSubmit={submit} noValidate className="mb-8 rounded-2xl border-2 border-ink bg-card p-4 md:p-5">
      <div className="grid grid-cols-2 gap-3 md:grid-cols-4">
        <Field label="Name" value={values.name} onChange={set('name')} className="col-span-2" />
        <div id={extraId} className={`${extraOpen ? 'grid' : 'hidden'} col-span-2 grid-cols-2 gap-3 md:contents`}>
        <Field label="Venue" value={values.venue} onChange={set('venue')} className="col-span-2 md:col-span-1" />
        <SelectField label="Category" value={values.category} onChange={set('category')} className="col-span-2 md:col-span-1">
          <option value="">Any</option>
          {CATEGORIES.map((c) => (
            <option key={c} value={c}>
              {c.charAt(0) + c.slice(1).toLowerCase()}
            </option>
          ))}
        </SelectField>
        <Field label="From" type="date" value={values.from} onChange={set('from')} error={errors.from} />
        <Field label="To" type="date" value={values.to} onChange={set('to')} error={errors.to} />
        <Field label="Min price (₹)" inputMode="decimal" value={values.minPrice} onChange={set('minPrice')} error={errors.minPrice} />
        <Field label="Max price (₹)" inputMode="decimal" value={values.maxPrice} onChange={set('maxPrice')} error={errors.maxPrice} />
        </div>
      </div>
      <div className="mt-4 flex flex-wrap justify-end gap-2">
        <button
          type="button"
          className="btn-secondary mr-auto md:hidden"
          aria-expanded={extraOpen}
          aria-controls={extraId}
          onClick={() => setShowMore((open) => !open)}
        >
          More filters
        </button>
        {active && (
          <button type="button" className="btn-secondary" onClick={() => { setValues(EMPTY); setErrors({}); onClear() }}>
            Clear filters
          </button>
        )}
        <button type="submit" className="btn-primary">
          <MagnifyingGlass size={18} aria-hidden="true" /> Search
        </button>
      </div>
    </form>
  )
}

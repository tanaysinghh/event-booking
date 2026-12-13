import { expect, test } from 'vitest'
import { endOfDayForApi, startOfDayForApi, startsIn, toApiDateTime, toLocalInputValue } from './time'

test('the runner is pinned to IST, so these expectations are machine-independent', () => {
  expect(new Date('2027-01-20T00:00:00Z').getTimezoneOffset()).toBe(-330)
})

test('a local date-time from an input is sent as UTC with an offset', () => {
  expect(toApiDateTime('2027-01-20T19:30')).toBe('2027-01-20T14:00:00.000Z')
})

test('a "from" date starts at local midnight', () => {
  expect(startOfDayForApi('2027-01-20')).toBe('2027-01-19T18:30:00.000Z')
})

test('a "to" date includes the whole local day', () => {
  expect(endOfDayForApi('2027-01-20')).toBe('2027-01-20T18:29:59.999Z')
})

test('an API time is shown in a date-time input in local time', () => {
  expect(toLocalInputValue('2027-01-20T14:00:00Z')).toBe('2027-01-20T19:30')
})

test('time until the start is shown in days and hours, then hours and minutes', () => {
  const now = new Date('2027-01-10T10:00:00Z')
  expect(startsIn('2027-01-13T14:30:00Z', now)).toBe('Starts in 3d 4h')
  expect(startsIn('2027-01-10T15:20:00Z', now)).toBe('Starts in 5h 20m')
  expect(startsIn('2027-01-10T10:12:00Z', now)).toBe('Starts in 12m')
  expect(startsIn('2027-01-10T10:00:30Z', now)).toBe('Starts in under a minute')
})

test('an event that has started has no countdown', () => {
  const now = new Date('2027-01-10T10:00:00Z')
  expect(startsIn('2027-01-10T10:00:00Z', now)).toBeNull()
  expect(startsIn('2027-01-09T10:00:00Z', now)).toBeNull()
})

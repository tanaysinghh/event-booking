import { expect, test } from 'vitest'
import { endOfDayForApi, startOfDayForApi, toApiDateTime, toLocalInputValue } from './time'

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

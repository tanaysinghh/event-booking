import { expect, test } from 'vitest'
import { formatInr, toPaise, totalPaise } from './money'

test('prices become whole paise, so no floating-point drift survives', () => {
  expect(toPaise(1499.5)).toBe(149950)
  expect(toPaise(0.1)).toBe(10)
  expect(toPaise(1000000)).toBe(100000000)
})

test('totals are multiplied in paise: 0.10 x 3 is exactly 0.30', () => {
  expect(0.1 * 3).not.toBe(0.3) // the bug this module exists to avoid
  expect(totalPaise(0.1, 3)).toBe(30)
  expect(formatInr(totalPaise(0.1, 3))).toBe('₹0.30')
})

test('amounts are shown in rupees with Indian digit grouping', () => {
  expect(formatInr(449850)).toBe('₹4,498.50')
  expect(formatInr(123456789)).toBe('₹12,34,567.89')
  expect(formatInr(0)).toBe('₹0.00')
})

test('a price whose x100 is inexact in binary still becomes the right paise', () => {
  expect(19.99 * 100).not.toBe(1999) // 1998.9999999999998: truncating would lose a paisa
  expect(toPaise(19.99)).toBe(1999)
  expect(formatInr(totalPaise(19.99, 3))).toBe('₹59.97')
})

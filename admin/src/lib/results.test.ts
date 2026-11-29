import { describe, expect, test } from 'vitest'
import { showDay } from './format'
import { noPurchases, resultRows, showDollars, showRatio } from './results'

const arm = (variant: string, purchases: number, customers: number | null = 10) => ({
  variant,
  purchases,
  revenue: purchases * 2.99,
  customers,
})

describe('resultRows', () => {
  test('gives each arm in order, then what fell in no arm, with bars scaled to the most purchases', () => {
    const rows = resultRows({
      arms: [arm('control', 2), arm('test', 4)],
      other: { purchases: 1, revenue: null, customers: null },
    })

    expect(rows.map(({ variant, bar, perCustomer }) => ({ variant, bar, perCustomer }))).toEqual([
      { variant: 'control', bar: 50, perCustomer: 0.2 },
      { variant: 'test', bar: 100, perCustomer: 0.4 },
      { variant: null, bar: 25, perCustomer: null },
    ])
  })

  test('leaves out the row of no arm when nothing fell there, and draws no bar when nothing was bought', () => {
    const rows = resultRows({ arms: [arm('control', 0, 0), arm('test', 0, null)], other: null })

    expect(rows.map(({ variant, bar, perCustomer }) => ({ variant, bar, perCustomer }))).toEqual([
      { variant: 'control', bar: 0, perCustomer: null },
      { variant: 'test', bar: 0, perCustomer: null },
    ])
  })
})

describe('noPurchases', () => {
  test('is true only when no arm and nothing outside them has a purchase', () => {
    expect(noPurchases({ arms: [arm('a', 0)], other: null })).toBe(true)
    expect(noPurchases({ arms: [arm('a', 0)], other: { purchases: 1, revenue: 1, customers: 1 } })).toBe(false)
    expect(noPurchases({ arms: [arm('a', 0), arm('b', 1)], other: null })).toBe(false)
  })
})

describe('the formats', () => {
  test('say dollars, a ratio and a day, and what was not split', () => {
    expect(showDollars(1234.5)).toBe('$1,234.50')
    expect(showDollars(null)).toBe('Not split')
    expect(showRatio(1 / 3)).toBe('0.333')
    expect(showRatio(null)).toBe('—')
    expect(showDay('2026-11-02')).toBe('2 Nov 2026')
  })
})

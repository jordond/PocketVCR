import { describe, expect, test } from 'vitest'
import { describeChange, formatValue, keyLabel } from './words'

describe('a value in its unit', () => {
  test('is a whole count, a share, dollars or a ratio', () => {
    expect(formatValue(1234.4, 'count')).toBe('1,234')
    expect(formatValue(0.5, 'percent')).toBe('50%')
    expect(formatValue(0.1234, 'percent')).toBe('12.3%')
    expect(formatValue(1000, 'usd')).toBe('$1,000.00')
    expect(formatValue(1.25, 'ratio')).toBe('1.3')
    expect(formatValue(7, 'text')).toBe('7')
  })

  test('is the dash when there is none', () => {
    expect(formatValue(null, 'count')).toBe('—')
  })
})

describe('a change', () => {
  test('in a share is in points, and under a twentieth of a point is none', () => {
    expect(describeChange(0.25, 0.3, 'percent')).toBe('Down 5 points')
    expect(describeChange(0.2504, 0.25, 'percent')).toBe('No change')
    expect(describeChange(0.2506, 0.25, 'percent')).toBe('Up 0.1 points')
  })

  test('in a count is a percent of the one before, and under a twentieth of a percent is none', () => {
    expect(describeChange(10_004, 10_000, 'count')).toBe('No change')
    expect(describeChange(10_006, 10_000, 'count')).toBe('Up 0.1%')
    expect(describeChange(50, 200, 'usd')).toBe('Down 75%')
  })

  test('from none is up from none, or none at all', () => {
    expect(describeChange(0, 0, 'count')).toBe('No change')
    expect(describeChange(3, 0, 'ratio')).toBe('Up from none')
  })

  test('is not said when either value is missing', () => {
    expect(describeChange(null, 3, 'count')).toBeNull()
    expect(describeChange(3, null, 'percent')).toBeNull()
  })
})

describe('a key', () => {
  test('reads as words, first letter up', () => {
    expect(keyLabel('tape_created')).toBe('Tape created')
    expect(keyLabel('ios')).toBe('Ios')
  })
})

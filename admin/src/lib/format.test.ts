import { describe, expect, test } from 'vitest'
import { count, dollars, fraction, NoValue, percent, showDay, versionName, whole } from './format'

describe('a figure', () => {
  test('reads with its separators and its unit', () => {
    expect(whole(12_345.6)).toBe('12,346')
    expect(fraction(2.345)).toBe('2.3')
    expect(fraction(2.3456, 3)).toBe('2.346')
    expect(fraction(2, 3)).toBe('2')
    expect(percent(0.256)).toBe('25.6%')
    expect(dollars(12.5)).toBe('$12.50')
  })

  test('that is not there is the one dash', () => {
    expect(NoValue).toBe('—')
  })
})

describe('a count', () => {
  test('takes the singular for one and the plural for the rest', () => {
    expect(count(1, 'problem')).toBe('1 problem')
    expect(count(0, 'problem')).toBe('0 problems')
    expect(count(3, 'warning')).toBe('3 warnings')
    expect(count(2, 'entry', 'entries')).toBe('2 entries')
    expect(count(1200, 'install')).toBe('1,200 installs')
  })
})

describe('a version', () => {
  test('is v and its number, or nothing published', () => {
    expect(versionName(12)).toBe('v12')
    expect(versionName(null)).toBe('nothing published')
  })
})

describe('a day', () => {
  test('reads in UTC, and what is not a day is shown as it is', () => {
    expect(showDay('2026-11-02')).toBe('2 Nov 2026')
    expect(showDay('soon')).toBe('soon')
  })
})

import { isInstant } from '@pocketvcr/shared'
import { describe, expect, test } from 'vitest'
import { fromLocalInput, showInstant, toLocalInput } from './datetime'

const Toronto = 'America/Toronto'
const London = 'Europe/London'

describe('a local date and time', () => {
  test('is stored as UTC with whole seconds, an instant the app reads', () => {
    const instant = fromLocalInput('2026-12-01T00:00', Toronto)

    expect(instant).toBe('2026-12-01T05:00:00Z')
    expect(isInstant(instant ?? '')).toBe(true)
    expect(fromLocalInput('2026-07-01T00:00', Toronto)).toBe('2026-07-01T04:00:00Z')
    expect(fromLocalInput('2026-07-01T12:30:15', London)).toBe('2026-07-01T11:30:15Z')
  })

  test('is nothing when empty or unreadable', () => {
    expect(fromLocalInput('', Toronto)).toBeUndefined()
    expect(fromLocalInput('tomorrow', Toronto)).toBeUndefined()
    expect(fromLocalInput('2026-02-30T00:00', Toronto)).toBeUndefined()
  })

  test('is nothing yet while its year is still being typed, never a year of the 1900s', () => {
    for (const local of [
      '0002-12-01T00:00',
      '0020-12-01T00:00',
      '0202-12-01T00:00',
      '1999-12-01T00:00',
      '2101-01-01T00:00',
    ]) {
      expect(fromLocalInput(local, Toronto)).toBeUndefined()
    }
    expect(fromLocalInput('2026-12-01T00:00', Toronto)).toBe('2026-12-01T05:00:00Z')
  })

  test('either side of the spring change reads with the offset of its own side', () => {
    expect(fromLocalInput('2026-03-08T01:30', Toronto)).toBe('2026-03-08T06:30:00Z')
    expect(fromLocalInput('2026-03-08T03:30', Toronto)).toBe('2026-03-08T07:30:00Z')
  })

  test('in the hour the clocks skip lands as far past the change as it was written', () => {
    expect(fromLocalInput('2026-03-08T02:30', Toronto)).toBe('2026-03-08T07:30:00Z')
  })

  test('in the hour the clocks show twice is the first of the two', () => {
    expect(fromLocalInput('2026-11-01T01:30', Toronto)).toBe('2026-11-01T05:30:00Z')
  })
})

describe('a stored instant', () => {
  test('is shown on the clocks of the zone, either side of a change', () => {
    expect(toLocalInput('2026-12-01T05:00:00Z', Toronto)).toBe('2026-12-01T00:00')
    expect(toLocalInput('2026-11-01T05:30:00Z', Toronto)).toBe('2026-11-01T01:30')
    expect(toLocalInput('2026-11-01T06:30:00Z', Toronto)).toBe('2026-11-01T01:30')
    expect(toLocalInput('2026-03-29T01:00:00Z', London)).toBe('2026-03-29T02:00')
  })

  test('keeps its seconds when they are not zero, and reads one written with an offset', () => {
    expect(toLocalInput('2026-12-01T05:00:07Z', Toronto)).toBe('2026-12-01T00:00:07')
    expect(toLocalInput('2026-12-01T00:00:00-05:00', Toronto)).toBe('2026-12-01T00:00')
  })

  test('round-trips through the form across the year', () => {
    for (const instant of [
      '2026-01-15T17:45:00Z',
      '2026-03-08T07:00:00Z',
      '2026-06-30T23:59:00Z',
      '2026-11-01T07:00:00Z',
    ]) {
      expect(fromLocalInput(toLocalInput(instant, Toronto), Toronto)).toBe(instant)
    }
  })

  test('shows nothing when absent or unreadable', () => {
    expect(toLocalInput(undefined, Toronto)).toBe('')
    expect(toLocalInput('soon', Toronto)).toBe('')
  })
})

describe('an instant shown to a person', () => {
  test('names its zone, and its seconds only when asked', () => {
    const at = Date.parse('2026-12-01T05:00:07Z')

    expect(showInstant(at, { zone: Toronto })).toBe('1 Dec 2026, 00:00 GMT-5')
    expect(showInstant(at, { zone: Toronto, seconds: true })).toBe('1 Dec 2026, 00:00:07 GMT-5')
    expect(showInstant('2026-12-01T05:00:07Z', { zone: London, seconds: true })).toBe('1 Dec 2026, 05:00:07 GMT')
  })

  test('is the text as given when it does not read', () => {
    expect(showInstant('soon')).toBe('soon')
  })
})

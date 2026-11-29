export { showInstant } from './datetime'

/**
 * Shown when there is no figure: a share of nothing, a ratio with no customers.
 */
export const NoValue = '—'

const Locale = 'en-US'

const Whole = new Intl.NumberFormat(Locale, { maximumFractionDigits: 0 })
const Percent = new Intl.NumberFormat(Locale, { style: 'percent', maximumFractionDigits: 1 })
const Dollars = new Intl.NumberFormat(Locale, { style: 'currency', currency: 'USD' })
const Fractions = new Map<number, Intl.NumberFormat>()

export const whole = (value: number): string => Whole.format(value)

/**
 * Formats `value` with at most `digits` digits after the point, and none when they are zeros.
 */
export function fraction(value: number, digits = 1): string {
  let format = Fractions.get(digits)
  if (format === undefined) {
    format = new Intl.NumberFormat(Locale, { maximumFractionDigits: digits })
    Fractions.set(digits, format)
  }
  return format.format(value)
}

/**
 * Formats a share, 0 to 1, as a percent with at most one decimal: `0.256` gives `25.6%`.
 */
export const percent = (value: number): string => Percent.format(value)

export const dollars = (value: number): string => Dollars.format(value)

/**
 * Formats `n` with its noun, singular for one: `count(1, 'problem')` gives `1 problem`, `count(3,
 * 'problem')` gives `3 problems`. Pass `many` when the plural is not the noun plus `s`.
 */
export const count = (n: number, one: string, many = `${one}s`): string => `${whole(n)} ${n === 1 ? one : many}`

/**
 * Formats a version the way the dashboard names it: `v12`, or `nothing published` for none.
 */
export const versionName = (version: number | null): string => (version === null ? 'nothing published' : `v${version}`)

/**
 * Formats a whole day, `YYYY-MM-DD`, as `2 Nov 2026`. Reads it in UTC, like RevenueCat's days and
 * the counts' days. Shows a value that is not a day unchanged.
 */
export function showDay(day: string): string {
  const at = Date.parse(`${day}T00:00:00Z`)
  if (Number.isNaN(at)) return day
  return new Intl.DateTimeFormat('en-GB', { timeZone: 'UTC', day: 'numeric', month: 'short', year: 'numeric' }).format(
    at,
  )
}

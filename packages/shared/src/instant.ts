import { z } from 'zod'

/**
 * Matches the instants `kotlin.time.Instant.parse` reads, with or without fractional seconds. Write
 * them in UTC with whole seconds. The app writes an instant back in that form, so any other form
 * reads the same here but differs once the app has stored it.
 */
export const InstantPattern = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d+)?(Z|[+-]\d{2}:\d{2})$/

const InstantFields = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2}):(\d{2})(?:\.(\d+))?(?:Z|[+-](\d{2}):(\d{2}))$/

/**
 * Checks whether `text` is an instant the app's `Instant.parse` reads: it matches `InstantPattern`
 * and is a real instant. The date exists (no month 13, no 30 February), the hour is at most 23, the
 * second at most 59, the fraction has at most 9 digits and an offset is at most 18:00. The pattern
 * alone accepts all of these, and the app drops the whole promo when it fails to read one.
 */
export function isInstant(text: string): boolean {
  const fields = InstantFields.exec(text)
  if (fields === null || Number.isNaN(Date.parse(text))) return false
  const [year, month, day, hour, minute, second] = fields.slice(1, 7).map(Number) as [
    number,
    number,
    number,
    number,
    number,
    number,
  ]
  const fraction = fields[7] ?? ''
  const offsetHour = Number(fields[8] ?? 0)
  const offsetMinute = Number(fields[9] ?? 0)
  if (hour > 23 || minute > 59 || second > 59 || fraction.length > 9) return false
  if (offsetMinute > 59 || offsetHour * 60 + offsetMinute > 18 * 60) return false
  const date = new Date(Date.UTC(year, month - 1, day, hour, minute, second))
  date.setUTCFullYear(year)
  return (
    date.getUTCFullYear() === year &&
    date.getUTCMonth() === month - 1 &&
    date.getUTCDate() === day &&
    date.getUTCHours() === hour &&
    date.getUTCMinutes() === minute &&
    date.getUTCSeconds() === second
  )
}

/**
 * Builds a schema for an instant as text: `InstantPattern`, then `isInstant`, which refuses with
 * the `doesNotExist` message. The served reader and the publish check differ only in that message.
 */
const instantText = (doesNotExist: string | ((issue: { input: unknown }) => string)) =>
  z
    .string()
    .regex(InstantPattern, 'an ISO-8601 instant, such as 2026-12-01T00:00:00Z')
    .refine(isInstant, { error: doesNotExist })

/**
 * Instant schema for the served reader and a condition's criteria.
 */
export const instant = instantText('an instant that exists, such as 2026-12-01T00:00:00Z')

/**
 * Instant schema for the publish check on a promo. Its message quotes the text it refuses.
 */
export const publishInstant = instantText(
  (issue) =>
    `${String(issue.input)} is not an instant that exists (a month, day, hour or second out of range, or a fraction of more than 9 digits)`,
)

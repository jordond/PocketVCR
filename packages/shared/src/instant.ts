import { z } from 'zod'

/**
 * The instants `kotlin.time.Instant.parse` reads, with or without fractional seconds. Write them in
 * UTC with whole seconds: the app writes an instant back in that form, so another reads the same
 * here but not the same once the app has kept it.
 */
export const InstantPattern = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d+)?(Z|[+-]\d{2}:\d{2})$/

const InstantFields = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2}):(\d{2})(?:\.(\d+))?(?:Z|[+-](\d{2}):(\d{2}))$/

/**
 * Whether `text` is an instant the app's `Instant.parse` reads: `InstantPattern`, and a real one. The
 * date exists (no month 13, no 30 February), the hour is at most 23 and the second at most 59, the
 * fraction has at most 9 digits and an offset is at most 18:00. The pattern alone lets these through,
 * and the app, failing to read one, drops the whole promo.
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
 * An instant as text: `InstantPattern`, then `isInstant`, whose refusal says `doesNotExist`. The
 * served reader and the publish check differ only in that message.
 */
const instantText = (doesNotExist: string | ((issue: { input: unknown }) => string)) =>
  z
    .string()
    .regex(InstantPattern, 'an ISO-8601 instant, such as 2026-12-01T00:00:00Z')
    .refine(isInstant, { error: doesNotExist })

/**
 * An instant as the served reader and a condition's criteria read it.
 */
export const instant = instantText('an instant that exists, such as 2026-12-01T00:00:00Z')

/**
 * An instant as the publish check reads a promo's, naming the text it refuses.
 */
export const publishInstant = instantText(
  (issue) =>
    `${String(issue.input)} is not an instant that exists (a month, day, hour or second out of range, or a fraction of more than 9 digits)`,
)

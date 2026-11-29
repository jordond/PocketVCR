/*
 * Converts a promo's `from` and `to` between the form and the document. The form shows a local
 * date and time in the operator's zone (`<input type="datetime-local">`, `2026-12-01T00:00`).
 * The document holds the instant in UTC with whole seconds (`2026-12-01T05:00:00Z`), the same
 * form the app writes.
 */

/**
 * Returns the operator's time zone, as the browser names it (`America/Toronto`).
 */
export const localZone = (): string => Intl.DateTimeFormat().resolvedOptions().timeZone

const LocalPattern = /^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2})(?::(\d{2}))?$/

function wallClock(at: number, zone: string): number[] {
  const parts = new Intl.DateTimeFormat('en-US', {
    timeZone: zone,
    hourCycle: 'h23',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
  }).formatToParts(at)
  const part = (type: Intl.DateTimeFormatPartTypes): number => Number(parts.find((each) => each.type === type)?.value)
  return [part('year'), part('month'), part('day'), part('hour'), part('minute'), part('second')]
}

/**
 * Returns how far `zone`'s clocks are ahead of UTC at `at`, in milliseconds.
 */
function offsetAt(at: number, zone: string): number {
  const [year = 0, month = 1, day = 1, hour = 0, minute = 0, second = 0] = wallClock(at, zone)
  return wallAsUtc(year, month, day, hour, minute, second) - Math.floor(at / 1000) * 1000
}

const pad = (value: number, width = 2): string => String(value).padStart(width, '0')

/**
 * Formats `instant` as the form shows it in `zone`: `2026-12-01T00:00`, with seconds only when they
 * are not zero. Returns an empty string for an instant that does not parse.
 */
export function toLocalInput(instant: string | undefined, zone: string = localZone()): string {
  if (instant === undefined) return ''
  const at = Date.parse(instant)
  if (Number.isNaN(at)) return ''
  const [year = 0, month = 1, day = 1, hour = 0, minute = 0, second = 0] = wallClock(at, zone)
  const base = `${pad(year, 4)}-${pad(month)}-${pad(day)}T${pad(hour)}:${pad(minute)}`
  return second === 0 ? base : `${base}:${pad(second)}`
}

/**
 * Years a promo's dates may fall in. A year outside the range means the date is still being typed.
 */
export const YearRange = { from: 2000, to: 2100 } as const

/**
 * Returns the instant of a wall time read as UTC. `Date.UTC` would read years 0 to 99 as 1900 to
 * 1999, so the date is set field by field.
 */
function wallAsUtc(year: number, month: number, day: number, hour: number, minute: number, second: number): number {
  const date = new Date(0)
  date.setUTCFullYear(year, month - 1, day)
  date.setUTCHours(hour, minute, second, 0)
  return date.getTime()
}

/**
 * Converts `local`, a date and time on `zone`'s clocks, to the instant the document holds: UTC,
 * whole seconds, `Z`. Returns undefined for an empty or unreadable value, a date that does not
 * exist, or a year outside `YearRange`, which a date typed field by field passes through. A time
 * the clocks skip when they go forward is read with the offset from before the change, so it lands
 * as far past the change as it was written past the skipped hour. A time they show twice when they
 * go back resolves to the first.
 */
export function fromLocalInput(local: string, zone: string = localZone()): string | undefined {
  const fields = LocalPattern.exec(local)
  if (fields === null) return undefined
  const [year, month, day, hour, minute, second] = fields.slice(1, 7).map((field) => Number(field ?? 0)) as [
    number,
    number,
    number,
    number,
    number,
    number,
  ]
  if (year < YearRange.from || year > YearRange.to) return undefined
  const asUtc = wallAsUtc(year, month, day, hour, minute, second)
  const check = new Date(asUtc)
  if (check.getUTCMonth() !== month - 1 || check.getUTCDate() !== day || hour > 23 || minute > 59 || second > 59) {
    return undefined
  }
  // Reads the offsets a day either side. They are equal away from a clock change and differ at one.
  const earlier = offsetAt(asUtc - 86_400_000, zone)
  const later = offsetAt(asUtc + 86_400_000, zone)
  const candidates = [asUtc - earlier, asUtc - later].filter((at) => offsetAt(at, zone) === asUtc - at)
  const at = candidates.length > 0 ? Math.min(...candidates) : asUtc - earlier
  return `${new Date(at).toISOString().slice(0, 19)}Z`
}

/**
 * Formats `instant` for a person to read, in `zone`, with the zone named: `1 Dec 2026, 00:00
 * GMT-5`. With `seconds`, formats `1 Dec 2026, 00:00:07 GMT-5`, to tell a time apart from
 * one a moment before.
 */
export function showInstant(
  instant: string | number,
  { zone = localZone(), seconds = false }: { zone?: string; seconds?: boolean } = {},
): string {
  const at = typeof instant === 'number' ? instant : Date.parse(instant)
  if (Number.isNaN(at)) return String(instant)
  return new Intl.DateTimeFormat('en-GB', {
    timeZone: zone,
    day: 'numeric',
    month: 'short',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    ...(seconds ? { second: '2-digit' } : {}),
    timeZoneName: 'short',
  }).format(at)
}

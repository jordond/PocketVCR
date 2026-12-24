import { isObject, type JsonObject } from './json'
import { showInstant } from './datetime'

/*
 * Describes a condition's criteria in the operator's words. Criteria are flat and ANDed. An empty
 * set matches everyone. A criterion fails when the install did not send its fact, so targeting that
 * cannot be judged never widens to everyone.
 */

const PlatformNames: Record<string, string> = { android: 'Android', ios: 'iOS' }

export const platformName = (platform: string): string => PlatformNames[platform] ?? platform

const strings = (value: unknown): string[] =>
  Array.isArray(value) ? value.filter((each): each is string => typeof each === 'string') : []

const listed = (items: string[]): string =>
  items.length <= 1 ? (items[0] ?? '') : `${items.slice(0, -1).join(', ')} or ${items.at(-1) ?? ''}`

const text = (value: unknown): string | undefined => (typeof value === 'string' && value !== '' ? value : undefined)
const whole = (value: unknown): number | undefined => (typeof value === 'number' ? value : undefined)

/**
 * Describes the bounds of a range in words: "from 1.2", "up to 1.4", "1.2 to 1.4".
 */
function bounds(min: unknown, max: unknown): string | null {
  const from = typeof min === 'number' ? String(min) : text(min)
  const to = typeof max === 'number' ? String(max) : text(max)
  if (from === undefined && to === undefined) return null
  if (to === undefined) return `${from ?? ''} or later`
  if (from === undefined) return `${to} or earlier`
  return `${from} to ${to}, both included`
}

/**
 * Returns one sentence for each criterion `criteria` names, in the order the form shows them.
 */
export function describeCriteria(criteria: JsonObject): string[] {
  const lines: string[] = []
  const platforms = strings(criteria.platforms)
  if (platforms.length > 0) lines.push(`On ${listed(platforms.map(platformName))}.`)
  const versions = bounds(criteria.minVersion, criteria.maxVersion)
  if (versions !== null) lines.push(`App version ${versions}.`)
  const builds = bounds(criteria.minBuild, criteria.maxBuild)
  if (builds !== null) lines.push(`Build ${builds}.`)
  if (criteria.member === true) lines.push('Members only.')
  if (criteria.member === false) lines.push('Guests only.')
  const locales = strings(criteria.locales)
  if (locales.length > 0) lines.push(`Language ${listed(locales)}, or a regional form of one.`)
  if (isObject(criteria.percent)) {
    const min = whole(criteria.percent.min) ?? 0
    const max = whole(criteria.percent.max) ?? 100
    const seed = text(criteria.percent.seed)
    const buckets = max - min === 1 ? `bucket ${min}` : `buckets ${min} to ${max - 1}`
    lines.push(
      max <= min
        ? 'No installs: the slice of buckets is empty.'
        : `Installs in ${buckets} of 100 (${max - min}%), by ${seed === undefined ? "the condition's id" : `the seed ${seed}`}.`,
    )
  }
  const from = text(criteria.from)
  const to = text(criteria.to)
  if (from !== undefined || to !== undefined) {
    lines.push(
      from === undefined
        ? `Until ${showInstant(to ?? '')}.`
        : to === undefined
          ? `From ${showInstant(from)}.`
          : `From ${showInstant(from)} until ${showInstant(to)}.`,
    )
  }
  const installs = strings(criteria.installs)
  if (installs.length > 0) {
    lines.push(installs.length === 1 ? 'The test device.' : `One of ${installs.length} test devices.`)
  }
  return lines
}

/**
 * Returns `criteria` with `key` set to `value`, or removed when `value` is undefined.
 */
export function withCriterion(criteria: JsonObject, key: string, value: unknown): JsonObject {
  const next = { ...criteria }
  if (value === undefined) delete next[key]
  else next[key] = value
  return next
}

/**
 * Returns the criteria of `condition`, or an empty set when it has none that parse as an object.
 */
export const criteriaOf = (condition: JsonObject): JsonObject =>
  isObject(condition.criteria) ? condition.criteria : {}

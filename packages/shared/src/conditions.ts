import { z } from 'zod'
import { instant } from './instant'
import { isObject } from './lenient'
import { named, notAnObjectKey, percentBound } from './strict'

/*
 * Conditions decide who a part of the stored document applies to. The rules: a condition's criteria
 * are flat and ANDed, an empty condition matches everyone, and a criterion fails when the request
 * did not send its fact. Targeting that cannot be judged therefore never widens to everyone.
 *
 * This file reads criteria strictly, for the Worker and for the publish check. A condition whose
 * criteria do not parse (a criterion this release does not know, a value of the wrong type) matches
 * no one. The stored reader keeps criteria as written, so a later release's criterion fails closed
 * on an older Worker instead of being dropped and widening the condition.
 */

/**
 * Platforms a condition can name, as the app sends them in `X-PVCR-Platform`.
 */
export const ConditionPlatforms = ['android', 'ios'] as const

/**
 * Holds what the app says about itself, one header per fact (`RequestHeader`). Every fact is a
 * claim and none is stored. A fact the request did not send is absent. The Worker passes the time
 * to judge a condition at separately.
 */
export type ConfigFacts = {
  install?: string
  platform?: string
  version?: string
  build?: string
  locale?: string
  member?: boolean
}

/**
 * Matches a slug: lower-case letters and digits in words joined by single
 * hyphens, such as `ios-1-2`.
 */
export const ConditionIdPattern = /^[a-z0-9]+(?:-[a-z0-9]+)*$/

/**
 * Matches a version in a criterion: one to four dotted whole numbers, such as `1.2` or `1.10.3`.
 */
export const VersionPattern = /^\d+(?:\.\d+){0,3}$/

/**
 * Matches the leading dotted numbers of a version fact. Anything after them (`-beta`,
 * ` (42)`) is ignored.
 */
const VersionPrefix = /^\d+(?:\.\d+)*/

/**
 * Matches a language tag in a criterion, such as `en` or `fr-CA`.
 */
export const LocalePattern = /^[A-Za-z]{2,3}(?:[-_][A-Za-z0-9]{2,8})*$/

export const InstallsMax = 20

/**
 * Criteria fields, flat and ANDed. Every one is optional. An empty object matches everyone.
 */
const CriteriaFields = z.strictObject({
  platforms: z
    .array(
      z.enum(ConditionPlatforms, {
        error: (issue) => `${String(issue.input)} is not a platform a condition names (${named(ConditionPlatforms)})`,
      }),
    )
    .min(1, 'platforms names at least one platform')
    .optional(),
  minVersion: z.string().regex(VersionPattern, 'a version, such as 1.2 or 1.10.3').optional(),
  maxVersion: z.string().regex(VersionPattern, 'a version, such as 1.2 or 1.10.3').optional(),
  minBuild: z.number().int().min(0).optional(),
  maxBuild: z.number().int().min(0).optional(),
  member: z.boolean().optional(),
  locales: z
    .array(z.string().regex(LocalePattern, 'a language tag, such as en or fr-CA'))
    .min(1, 'locales names at least one language tag')
    .optional(),
  percent: z
    .strictObject({
      /**
       * Seed the install id is bucketed with. Defaults to the condition's id.
       */
      seed: z.string().min(1).max(64).optional(),
      min: percentBound.default(0),
      max: percentBound.default(100),
    })
    .optional(),
  from: instant.optional(),
  /**
   * End of the window, exclusive.
   */
  to: instant.optional(),
  /**
   * Lists test devices, typed in by hand. These are the only install ids the server holds. Capped
   * at `InstallsMax` so the list never grows into a store of installs.
   */
  installs: z
    .array(z.string().min(1))
    .min(1, 'installs names at least one install id')
    .max(InstallsMax, `installs names at most ${InstallsMax} install ids: it is for test devices typed in by hand`)
    .optional(),
})

export const ConditionCriteria = CriteriaFields.check((ctx) => {
  const criteria = ctx.value
  const issue = (path: string, message: string) =>
    ctx.issues.push({ code: 'custom', input: criteria, path: [path], message })
  if ((criteria.minBuild !== undefined || criteria.maxBuild !== undefined) && criteria.platforms?.length !== 1) {
    issue(
      criteria.minBuild === undefined ? 'maxBuild' : 'minBuild',
      'a build bound names exactly one platform: android and ios number their builds apart',
    )
  }
  if (
    criteria.minVersion !== undefined &&
    criteria.maxVersion !== undefined &&
    compareVersions(criteria.minVersion, criteria.maxVersion) > 0
  ) {
    issue('maxVersion', `${criteria.maxVersion} is below minVersion (${criteria.minVersion})`)
  }
  if (criteria.minBuild !== undefined && criteria.maxBuild !== undefined && criteria.minBuild > criteria.maxBuild) {
    issue('maxBuild', `${criteria.maxBuild} is below minBuild (${criteria.minBuild})`)
  }
  if (criteria.percent !== undefined && criteria.percent.min > criteria.percent.max) {
    issue('percent', `percent.min (${criteria.percent.min}) is above percent.max (${criteria.percent.max})`)
  }
  if (
    criteria.from !== undefined &&
    criteria.to !== undefined &&
    Date.parse(criteria.from) >= Date.parse(criteria.to)
  ) {
    issue('to', `${criteria.to} is not after from (${criteria.from})`)
  }
})
export type ConditionCriteria = z.output<typeof ConditionCriteria>

/**
 * Stored reader's shape for a condition. Its criteria are parsed when it is judged
 * (`matchesCondition`).
 */
export const StoredCondition = z.object({
  id: z.string(),
  label: z.string().optional().catch(undefined),
  criteria: z.record(z.string(), z.unknown()),
})
export type StoredCondition = z.output<typeof StoredCondition>

export const PublishCondition = z.strictObject({
  id: z
    .string()
    .regex(ConditionIdPattern, 'a condition id is a slug: lower-case words joined by hyphens')
    .check(notAnObjectKey('a condition id')),
  label: z.string().min(1, 'a condition needs a label').max(80),
  description: z.string().max(280).optional(),
  criteria: ConditionCriteria,
})

const FnvOffsetBasis = 0x811c9dc5
const FnvPrime = 0x01000193
const Buckets = 100
const utf8 = new TextEncoder()

/**
 * Returns the bucket, 0 to 99, of `id` for `seed`: FNV-1a over the UTF-8 bytes of `seed:id`, 32
 * bits, modulo 100. It hashes bytes, not UTF-16 units, so every language computes the same bucket.
 * For an ASCII id, such as the app's UUID, the two are the same. An install lands in the same
 * bucket of one seed on every request. Its buckets under different seeds are unrelated, so it does
 * not land in the same half of every test.
 */
export function bucketOf(seed: string, id: string): number {
  let hash = FnvOffsetBasis
  for (const byte of utf8.encode(`${seed}:${id}`)) hash = Math.imul(hash ^ byte, FnvPrime)
  return (hash >>> 0) % Buckets
}

/**
 * Compares `a` with `b` as dotted numbers. Returns below zero, zero or above. `1.10` is above
 * `1.9`, and a missing part counts as 0, so `1.2` equals `1.2.0`.
 */
export function compareVersions(a: string, b: string): number {
  const left = a.split('.')
  const right = b.split('.')
  for (let at = 0; at < Math.max(left.length, right.length); at++) {
    const difference = Number(left[at] ?? 0) - Number(right[at] ?? 0)
    if (difference !== 0) return difference
  }
  return 0
}

const tag = (text: string): string => text.toLowerCase().replaceAll('_', '-')

/**
 * Checks whether the locale fact `fact` matches `wanted`: either the whole tag, or a tag
 * that begins with `wanted` at a subtag boundary. So `en` matches `en-CA` and `zh-Hant`
 * matches `zh-Hant-TW`.
 */
function matchesLocale(fact: string, wanted: string): boolean {
  const have = tag(fact)
  const want = tag(wanted)
  return have === want || have.startsWith(`${want}-`)
}

type Criterion = (criteria: ConditionCriteria, facts: ConfigFacts, now: number, id: string) => boolean

const Criteria: readonly Criterion[] = [
  (c, facts) =>
    c.platforms === undefined || (facts.platform !== undefined && (c.platforms as string[]).includes(facts.platform)),
  (c, facts) => {
    if (c.minVersion === undefined && c.maxVersion === undefined) return true
    const version = facts.version === undefined ? null : VersionPrefix.exec(facts.version)?.[0]
    if (version == null) return false
    return (
      (c.minVersion === undefined || compareVersions(version, c.minVersion) >= 0) &&
      (c.maxVersion === undefined || compareVersions(version, c.maxVersion) <= 0)
    )
  },
  (c, facts) => {
    if (c.minBuild === undefined && c.maxBuild === undefined) return true
    if (facts.build === undefined || !/^\d+$/.test(facts.build)) return false
    const build = Number(facts.build)
    return (c.minBuild === undefined || build >= c.minBuild) && (c.maxBuild === undefined || build <= c.maxBuild)
  },
  (c, facts) => c.member === undefined || (facts.member !== undefined && facts.member === c.member),
  (c, facts) =>
    c.locales === undefined ||
    (facts.locale !== undefined && c.locales.some((wanted) => matchesLocale(facts.locale as string, wanted))),
  (c, facts, _, id) => {
    if (c.percent === undefined) return true
    if (facts.install === undefined) return false
    const bucket = bucketOf(c.percent.seed ?? id, facts.install)
    return bucket >= c.percent.min && bucket < c.percent.max
  },
  (c, _, now) => (c.from === undefined || Date.parse(c.from) <= now) && (c.to === undefined || now < Date.parse(c.to)),
  (c, facts) => c.installs === undefined || (facts.install !== undefined && c.installs.includes(facts.install)),
]

/**
 * Checks whether `condition` holds for a request with `facts` at `now` (epoch ms). Every
 * criterion it names must hold, and a criterion whose fact is absent fails. Criteria that do
 * not parse match no one.
 */
export function matchesCondition(condition: StoredCondition, facts: ConfigFacts, now: number): boolean {
  if (!isObject(condition.criteria)) return false
  const criteria = ConditionCriteria.safeParse(condition.criteria)
  if (!criteria.success) return false
  return Criteria.every((holds) => holds(criteria.data, facts, now, condition.id))
}

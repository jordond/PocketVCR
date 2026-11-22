import { z } from 'zod'
import { notAnObjectKey } from './merge-config'
import { instant, isObject } from './remote-config'

/**
 * Conditions: who a part of the stored document applies to (docs/api.md, "Targeting"). Brewd's rules
 *: a condition's criteria are flat and ANDed, an empty one matches everyone, and a criterion
 * whose fact the request did not send fails, so targeting that cannot be judged never widens to
 * everyone.
 *
 * The criteria are read here strictly, for the Worker as for the publish check: a condition whose
 * criteria do not read (a criterion this release does not know, a value of the wrong type) matches no
 * one. The stored reader keeps them as they were written, so a later release's criterion fails closed
 * on an older Worker rather than being dropped and widening the condition.
 */

/** The platforms a condition can name, as the app sends them in `X-PVCR-Platform`. */
export const ConditionPlatforms = ['android', 'ios'] as const

/**
 * What the app says about itself, one header each (`RequestHeader`). All are claims and none is
 * stored; a fact the request did not send is absent. The time a condition is judged at is the
 * Worker's, passed beside them.
 */
export type ConfigFacts = {
  install?: string
  platform?: string
  version?: string
  build?: string
  locale?: string
  member?: boolean
}

/** A slug: lower-case letters and digits in words joined by single hyphens, as `ios-1-2`. */
export const ConditionIdPattern = /^[a-z0-9]+(?:-[a-z0-9]+)*$/

/** A version a criterion names: one to four dotted whole numbers, as `1.2` or `1.10.3`. */
export const VersionPattern = /^\d+(?:\.\d+){0,3}$/

/** The leading dotted numbers of a version fact; what follows them (`-beta`, ` (42)`) is ignored. */
const VersionPrefix = /^\d+(?:\.\d+)*/

/** A language tag a criterion names, as `en` or `fr-CA`. */
export const LocalePattern = /^[A-Za-z]{2,3}(?:[-_][A-Za-z0-9]{2,8})*$/

const named = (values: readonly string[]): string => values.join(', ')

const bound = z.number().int().min(0).max(100)

/** The most install ids an `installs` criterion names. */
export const InstallsMax = 20

/** The criteria, flat and ANDed. Every one is optional; an empty object matches everyone. */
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
      /** What the install id is bucketed with; the condition's id when absent. */
      seed: z.string().min(1).max(64).optional(),
      min: bound.default(0),
      max: bound.default(100),
    })
    .optional(),
  from: instant.optional(),
  /** The end of the window, which is not in it. */
  to: instant.optional(),
  /**
   * The owner's own test devices, typed in by hand: the only install ids the server holds. At most
   * [InstallsMax], so the list stays that and never becomes a store of installs.
   */
  installs: z
    .array(z.string().min(1))
    .min(1, 'installs names at least one install id')
    .max(InstallsMax, `installs names at most ${InstallsMax} install ids: it is for our own test devices`)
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

/** A condition as the stored reader keeps it: its criteria are read when it is judged ([matchesCondition]). */
export const StoredCondition = z.object({
  id: z.string(),
  label: z.string().optional().catch(undefined),
  criteria: z.record(z.string(), z.unknown()),
})
export type StoredCondition = z.output<typeof StoredCondition>

/** A condition as the publish check reads it: an id that is a slug, a label, and criteria that read. */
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
 * The bucket, 0 to 99, of [id] for [seed]: FNV-1a over the UTF-8 bytes of `seed:id`, 32 bits, modulo
 * 100. Brewd's hash, over bytes rather than UTF-16 units so it reads the same in any language; for an
 * id of ASCII, such as the app's UUID, the two are the same. One install falls in the same bucket of
 * one seed on every request, and in buckets of different seeds that have nothing to do with each
 * other, so it is not in the same half of every test.
 */
export function bucketOf(seed: string, id: string): number {
  let hash = FnvOffsetBasis
  for (const byte of utf8.encode(`${seed}:${id}`)) hash = Math.imul(hash ^ byte, FnvPrime)
  return (hash >>> 0) % Buckets
}

/**
 * [a] against [b] as dotted numbers: below zero, zero or above. `1.10` is above `1.9`, and a part one
 * leaves out is 0, so `1.2` is `1.2.0`.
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
 * Whether the locale fact [fact] is [wanted]: the whole tag, or a tag that begins with it at a subtag,
 * so `en` matches `en-CA` and `zh-Hant` matches `zh-Hant-TW`.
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
 * Whether [condition] holds for a request with [facts] at [now] (epoch ms). Every criterion it names
 * must hold, and one whose fact is absent does not. Criteria that do not read match no one.
 */
export function matchesCondition(condition: StoredCondition, facts: ConfigFacts, now: number): boolean {
  if (!isObject(condition.criteria)) return false
  const criteria = ConditionCriteria.safeParse(condition.criteria)
  if (!criteria.success) return false
  return Criteria.every((holds) => holds(criteria.data, facts, now, condition.id))
}

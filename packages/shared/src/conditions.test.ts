import { describe, expect, test } from 'vite-plus/test'
import { bucketOf, compareVersions, type ConfigFacts, matchesCondition } from './conditions'

const Now = Date.parse('2026-12-01T12:00:00Z')

const condition = (criteria: Record<string, unknown>, id = 'c') => ({ id, criteria })
const holds = (criteria: Record<string, unknown>, facts: ConfigFacts, now = Now, id = 'c') =>
  matchesCondition(condition(criteria, id), facts, now)

describe('bucketOf', () => {
  // Checks FNV-1a over the UTF-8 of `seed:id` against a second, separately written implementation.
  test.each([
    ['rollout', 'user-1', 17],
    ['flyer_after_tap', '00000000-0000-4000-8000-000000000000', 4],
    ['flyer_after_tap', '11111111-1111-4111-8111-111111111111', 34],
    ['ramp', 'é-ü', 19],
    ['', '', 53],
  ])('bucketOf(%j, %j) is %i', (seed, id, bucket) => {
    expect(bucketOf(seed, id)).toBe(bucket)
  })

  test('gives one id different buckets under different seeds', () => {
    expect(bucketOf('rollout-a', 'user-1')).not.toBe(bucketOf('rollout-b', 'user-1'))
  })

  test('spreads 10,000 ids over the 100 buckets', () => {
    const counts = Array.from({ length: 100 }, () => 0)
    for (let at = 0; at < 10_000; at++) {
      const bucket = bucketOf('rollout', `install-${at}`)
      expect(bucket).toBeGreaterThanOrEqual(0)
      expect(bucket).toBeLessThan(100)
      counts[bucket] = (counts[bucket] ?? 0) + 1
    }
    expect(Math.min(...counts)).toBeGreaterThan(50)
    expect(Math.max(...counts)).toBeLessThan(160)
  })
})

describe('compareVersions', () => {
  test.each([
    ['1.10', '1.9', 1],
    ['1.2', '1.2.0', 0],
    ['1.2.1', '1.2', 1],
    ['0.9', '1', -1],
  ])('%s against %s', (a, b, sign) => {
    expect(Math.sign(compareVersions(a, b))).toBe(sign)
  })
})

describe('matchesCondition', () => {
  test('an empty criteria matches everyone, even a request with no facts', () => {
    expect(holds({}, {})).toBe(true)
  })

  test('criteria that do not read match no one: an unknown criterion, a value of the wrong type', () => {
    expect(holds({ signedIn: true }, { member: true })).toBe(false)
    expect(holds({ member: 'yes' }, { member: true })).toBe(false)
  })

  test('platforms: one of them; no platform fact fails', () => {
    expect(holds({ platforms: ['ios'] }, { platform: 'ios' })).toBe(true)
    expect(holds({ platforms: ['ios'] }, { platform: 'android' })).toBe(false)
    expect(holds({ platforms: ['ios', 'android'] }, {})).toBe(false)
  })

  test('versions: inclusive bounds, as dotted numbers, a suffix ignored; no version fact fails', () => {
    const range = { minVersion: '1.2', maxVersion: '1.10' }
    expect(holds(range, { version: '1.2' })).toBe(true)
    expect(holds(range, { version: '1.2.0' })).toBe(true)
    expect(holds(range, { version: '1.10' })).toBe(true)
    expect(holds(range, { version: '1.9.4-beta' })).toBe(true)
    expect(holds(range, { version: '1.1.9' })).toBe(false)
    expect(holds(range, { version: '1.10.1' })).toBe(false)
    expect(holds(range, { version: 'beta' })).toBe(false)
    expect(holds(range, {})).toBe(false)
  })

  test('builds: inclusive bounds on a whole number; no build fact, or one that is not a number, fails', () => {
    const range = { platforms: ['android'], minBuild: 10, maxBuild: 20 }
    const android = { platform: 'android' }
    expect(holds(range, { ...android, build: '10' })).toBe(true)
    expect(holds(range, { ...android, build: '20' })).toBe(true)
    expect(holds(range, { ...android, build: '9' })).toBe(false)
    expect(holds(range, { ...android, build: '21' })).toBe(false)
    expect(holds(range, { ...android, build: '1.0' })).toBe(false)
    expect(holds(range, android)).toBe(false)
  })

  test('a build bound with no single platform does not read, so matches no one', () => {
    expect(holds({ minBuild: 1 }, { platform: 'ios', build: '5' })).toBe(false)
  })

  test('member: equal; no member fact fails', () => {
    expect(holds({ member: false }, { member: false })).toBe(true)
    expect(holds({ member: false }, { member: true })).toBe(false)
    expect(holds({ member: false }, {})).toBe(false)
  })

  test('locales: by the whole tag or a subtag prefix, in any case; no locale fact fails', () => {
    expect(holds({ locales: ['en'] }, { locale: 'en-CA' })).toBe(true)
    expect(holds({ locales: ['fr-CA'] }, { locale: 'fr-ca' })).toBe(true)
    expect(holds({ locales: ['fr-CA'] }, { locale: 'fr_CA' })).toBe(true)
    expect(holds({ locales: ['fr-CA'] }, { locale: 'fr-FR' })).toBe(false)
    expect(holds({ locales: ['fr-CA'] }, { locale: 'fr' })).toBe(false)
    expect(holds({ locales: ['en'] }, {})).toBe(false)
    expect(holds({ locales: ['zh-Hant'] }, { locale: 'zh-Hant-TW' })).toBe(true)
    expect(holds({ locales: ['zh-hant'] }, { locale: 'ZH-HANT-tw' })).toBe(true)
    expect(holds({ locales: ['zh-Hant'] }, { locale: 'zh-Hans-CN' })).toBe(false)
    expect(holds({ locales: ['zh-Hant'] }, { locale: 'zh-Hantx' })).toBe(false)
  })

  test('percent: half-open over the seed, the condition id when there is none; no install fails', () => {
    const bucket = bucketOf('ramp', 'install-1')
    const facts = { install: 'install-1' }
    expect(holds({ percent: { seed: 'ramp', min: bucket, max: bucket + 1 } }, facts)).toBe(true)
    expect(holds({ percent: { seed: 'ramp', min: bucket, max: bucket } }, facts)).toBe(false)
    expect(holds({ percent: { seed: 'ramp', min: bucket + 1, max: 100 } }, facts)).toBe(false)
    expect(holds({ percent: { min: bucket, max: bucket + 1 } }, facts, Now, 'ramp')).toBe(true)
    expect(holds({ percent: { min: 0, max: 100 } }, {})).toBe(false)
  })

  test('from and to: the window holds its start and not its end', () => {
    const window = { from: '2026-12-01T00:00:00Z', to: '2026-12-02T00:00:00Z' }
    expect(holds(window, {}, Date.parse('2026-12-01T00:00:00Z'))).toBe(true)
    expect(holds(window, {}, Date.parse('2026-12-01T23:59:59Z'))).toBe(true)
    expect(holds(window, {}, Date.parse('2026-12-02T00:00:00Z'))).toBe(false)
    expect(holds(window, {}, Date.parse('2026-11-30T23:59:59Z'))).toBe(false)
  })

  test('installs: listed; no install fails', () => {
    expect(holds({ installs: ['mine'] }, { install: 'mine' })).toBe(true)
    expect(holds({ installs: ['mine'] }, { install: 'yours' })).toBe(false)
    expect(holds({ installs: ['mine'] }, {})).toBe(false)
  })

  test('every criterion must hold', () => {
    const criteria = { platforms: ['ios'], member: false }
    expect(holds(criteria, { platform: 'ios', member: false })).toBe(true)
    expect(holds(criteria, { platform: 'ios', member: true })).toBe(false)
    expect(holds(criteria, { platform: 'ios' })).toBe(false)
  })
})

import { describe, expect, test } from 'vitest'
import type { JsonObject } from './json'
import { BlankInputs, factsOf, type SimulatorInputs, simulate, spread, timeOf } from './simulator'

/**
 * Loads the stored-config contract: a targeted document and what it serves each install.
 */
const fixtures = import.meta.glob<unknown>('../../../contract/stored-config/targeted*.json', {
  import: 'default',
  eager: true,
})

type Case = {
  facts: { install?: string; platform?: string; version?: string; build?: string; locale?: string; member?: boolean }
  at: string
  served: unknown
  matched: string[]
  arms: unknown[]
}

const fixture = (name: string): unknown => {
  const found = Object.entries(fixtures).find(([path]) => path.endsWith(`/${name}`))
  if (found === undefined) throw new Error(`no fixture ${name}`)
  return found[1]
}

const targeted = fixture('targeted.json') as JsonObject
const cases = fixture('targeted.cases.json') as Case[]

/**
 * Converts a case's facts to the simulator's field values: text, empty for not sent.
 */
const inputsOf = ({ facts, at }: Case): SimulatorInputs => ({
  platform: facts.platform ?? '',
  version: facts.version ?? '',
  build: facts.build ?? '',
  member: facts.member === undefined ? '' : String(facts.member),
  locale: facts.locale ?? '',
  install: facts.install ?? '',
  at,
})

describe('the simulator over the stored-config contract', () => {
  test.each(cases.map((each, index) => [index, each] as const))(
    'case %i is served what the Worker serves',
    (_, each) => {
      const result = simulate(targeted, inputsOf(each), 0)

      expect(result.config).toEqual(each.served)
      expect(result.matched).toEqual(each.matched)
      expect(result.experiments).toEqual(each.arms)
    },
  )
})

describe('the inputs', () => {
  test('a blank fact is not sent, and member is sent only as true or false', () => {
    expect(factsOf({ ...BlankInputs, platform: '', locale: ' ', member: 'maybe', install: ' abc ' })).toEqual({
      install: 'abc',
    })
    expect(factsOf({ ...BlankInputs, build: '42', version: '1.2' })).toEqual({
      platform: 'ios',
      version: '1.2',
      build: '42',
      locale: 'en-CA',
      member: false,
    })
  })

  test('the time is the instant picked, or now', () => {
    expect(timeOf({ ...BlankInputs, at: '2026-12-24T09:00:00Z' }, 5)).toBe(Date.parse('2026-12-24T09:00:00Z'))
    expect(timeOf(BlankInputs, 5)).toBe(5)
  })
})

describe('the spread', () => {
  const document = {
    experiments: [
      {
        key: 'split',
        arms: [
          { variant: 'a', percent: { min: 0, max: 50 } },
          { variant: 'b', percent: { min: 50, max: 90 } },
        ],
      },
      { key: 'off', enabled: false, arms: [{ variant: 'a', percent: { min: 0, max: 100 } }] },
    ],
  }
  let n = 0
  const ids = () => `00000000-0000-4000-8000-${String(n++).padStart(12, '0')}`

  test('counts ids by arm, and those in no arm by why', () => {
    const result = spread(document, 'split', BlankInputs, 0, 1000, ids)

    expect(result.total).toBe(1000)
    expect((result.arms.a ?? 0) + (result.arms.b ?? 0) + (result.outside['no-arm'] ?? 0)).toBe(1000)
    expect(result.arms.a).toBeGreaterThan(450)
    expect(result.arms.a).toBeLessThan(550)
    expect(result.outside['no-arm']).toBeGreaterThan(60)
  })

  test('an experiment that is off puts no one in an arm', () => {
    expect(spread(document, 'off', BlankInputs, 0, 10, ids)).toEqual({ total: 10, arms: {}, outside: { disabled: 10 } })
  })
})

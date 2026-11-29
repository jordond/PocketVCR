import { describe, expect, test } from 'vitest'
import { draftProblems } from './draft'
import {
  applyPreset,
  duplicateExperiment,
  evenRanges,
  experimentKeyProblem,
  isControl,
  isRetiredKey,
  newArm,
  newExperiment,
  Presets,
  rangeOf,
  segmentsOf,
  setBound,
  splitEvenly,
  unassigned,
  variantProblem,
} from './experiment-draft'

const arm = (variant: string, min: number, max: number, fields: Record<string, unknown> = {}) => ({
  variant,
  percent: { min, max },
  ...fields,
})
const ranges = (arms: unknown[]) => arms.map((each) => rangeOf(each))
const preset = (label: string) => Presets.find((each) => each.label === label) ?? { label, widths: [] }

describe('a new experiment', () => {
  test('is off, split 50/50 between a control and a test, and passes the check', () => {
    const made = newExperiment([])

    expect(made).toEqual({ key: 'new-test', enabled: false, arms: [arm('control', 0, 50), arm('test', 50, 100)] })
    expect(draftProblems({ experiments: [made] })).toEqual([])
  })

  test('a duplicate is a new test: a free key, off', () => {
    expect(duplicateExperiment({ key: 'flyer', enabled: true, arms: [arm('a', 0, 100)] }, ['flyer'])).toEqual({
      key: 'flyer-copy',
      enabled: false,
      arms: [arm('a', 0, 100)],
    })
  })
})

describe('keys and variants', () => {
  test('are slugs of at most 36 and 40 characters, used once', () => {
    expect(experimentKeyProblem('flyer_after_tap', [])).toBeNull()
    expect(experimentKeyProblem('x'.repeat(37), [])).toContain('At most 36')
    expect(experimentKeyProblem('flyer', ['flyer'])).toContain('used once')
    expect(variantProblem('keep', ['put_away'])).toBeNull()
    expect(variantProblem('keep', ['keep'])).toContain('used once')
    expect(variantProblem('Keep', [])).toContain('lower-case')
  })

  test("a key published before and not in the draft's version is retired", () => {
    expect(isRetiredKey('old', ['old', 'live'], ['live'])).toBe(true)
    expect(isRetiredKey('live', ['old', 'live'], ['live'])).toBe(false)
    expect(isRetiredKey('fresh', ['old'], [])).toBe(false)
  })
})

describe('arms', () => {
  test('an arm with no overrides and no promo patches is the control', () => {
    expect(isControl(arm('a', 0, 50))).toBe(true)
    expect(isControl(arm('a', 0, 50, { overrides: {}, promos: {} }))).toBe(true)
    expect(isControl(arm('b', 50, 100, { promos: { x: { tag: 'new' } } }))).toBe(false)
  })

  test('a new arm takes the buckets after the last', () => {
    expect(newArm([arm('a', 0, 40)])).toEqual(arm('arm-2', 40, 100))
    expect(newArm([])).toEqual(arm('control', 0, 100))
  })

  test('no new arm once the last arm reaches bucket 99: it would overlap it', () => {
    expect(newArm([arm('a', 0, 50), arm('b', 50, 100)])).toBeNull()
    expect(newArm([arm('a', 0, 40), arm('b', 60, 99)])).toEqual(arm('arm-3', 99, 100))
  })
})

describe('presets and the even split', () => {
  test('a preset splits the arms there are, adding the ones it needs, never removing one', () => {
    const two = [arm('a', 0, 100), arm('b', 0, 1)]

    expect(ranges(applyPreset(two, preset('50/50')) ?? [])).toEqual([
      { min: 0, max: 50 },
      { min: 50, max: 100 },
    ])
    expect(ranges(applyPreset(two, preset('10/90')) ?? [])).toEqual([
      { min: 0, max: 10 },
      { min: 10, max: 100 },
    ])
    const three = applyPreset(two, preset('33/33/34')) ?? []

    expect(ranges(three)).toEqual([
      { min: 0, max: 33 },
      { min: 33, max: 66 },
      { min: 66, max: 100 },
    ])
    expect(three[2]).toEqual(arm('arm-3', 66, 100))
    expect(applyPreset(three, preset('50/50'))).toBeNull()
  })

  test('split evenly gives every arm a share, the remainder to the last', () => {
    expect(evenRanges(3)).toEqual([
      { min: 0, max: 33 },
      { min: 33, max: 66 },
      { min: 66, max: 100 },
    ])
    expect(evenRanges(7).map(({ min, max }) => max - min)).toEqual([14, 14, 14, 14, 14, 15, 15])
    expect(ranges(splitEvenly([arm('a', 0, 10), arm('b', 20, 30)]))).toEqual([
      { min: 0, max: 50 },
      { min: 50, max: 100 },
    ])
  })
})

describe('editing a range', () => {
  const two = [arm('a', 0, 50), arm('b', 50, 100)]

  test('moves a shared bound on both arms', () => {
    expect(ranges(setBound(two, 0, 'max', 30))).toEqual([
      { min: 0, max: 30 },
      { min: 30, max: 100 },
    ])
    expect(ranges(setBound(two, 1, 'min', 70))).toEqual([
      { min: 0, max: 70 },
      { min: 70, max: 100 },
    ])
  })

  test('keeps each arm at least one bucket and inside the 100', () => {
    expect(ranges(setBound(two, 0, 'max', 100))).toEqual([
      { min: 0, max: 99 },
      { min: 99, max: 100 },
    ])
    expect(ranges(setBound(two, 0, 'max', 0))).toEqual([
      { min: 0, max: 1 },
      { min: 1, max: 100 },
    ])
    expect(ranges(setBound(two, 1, 'max', 140))).toEqual([
      { min: 0, max: 50 },
      { min: 50, max: 100 },
    ])
  })

  test('leaves a gap alone until the new bound runs into the neighbour', () => {
    const gapped = [arm('a', 0, 40), arm('b', 60, 100)]

    expect(ranges(setBound(gapped, 0, 'max', 45))).toEqual([
      { min: 0, max: 45 },
      { min: 60, max: 100 },
    ])
    expect(ranges(setBound(gapped, 0, 'max', 70))).toEqual([
      { min: 0, max: 70 },
      { min: 70, max: 100 },
    ])
  })

  test('every result passes the check', () => {
    for (const value of [-5, 0, 1, 49, 50, 99, 100, 120]) {
      for (const bound of ['min', 'max'] as const) {
        for (const index of [0, 1]) {
          const arms = setBound(two, index, bound, value)

          expect(draftProblems({ experiments: [{ key: 'k', arms }] })).toEqual([])
        }
      }
    }
  })
})

describe('the bar', () => {
  test('draws each arm and each gap in no arm', () => {
    const arms = [arm('a', 10, 40), arm('b', 60, 100)]

    expect(segmentsOf(arms)).toEqual([
      { min: 0, max: 10, arm: null },
      { min: 10, max: 40, arm: 0 },
      { min: 40, max: 60, arm: null },
      { min: 60, max: 100, arm: 1 },
    ])
    expect(unassigned(arms)).toBe(30)
    expect(segmentsOf([arm('a', 0, 100)])).toEqual([{ min: 0, max: 100, arm: 0 }])
  })
})

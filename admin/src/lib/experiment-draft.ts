import { ExperimentKeyMax, ExperimentKeyPattern, VariantMax } from '@pocketvcr/shared'
import { copyId, type DraftEntry, entityList, freeId } from './draft-list'
import { isObject, type JsonObject } from './json'

/**
 * One experiment of the draft's `experiments`, as the experiments screen edits it. An experiment's
 * arms split the 100 buckets of `exp:<key>`. Each range is half-open and holds at least one bucket,
 * and the ranges ascend without overlapping. They need not cover all 100: an install in no arm is
 * in no experiment. When two experiments share a leaf, the later one in the list wins.
 */
export type DraftExperiment = DraftEntry<'key'>

export type Range = { min: number; max: number }

export type DraftArm = JsonObject & { variant: string; percent: Range }

export const Buckets = 100

export const experimentList = entityList({
  idField: 'key',
  read: (document) => document.experiments,
  write: (document, experiments) => ({ ...document, experiments }),
})

export const { raw: rawExperiments, as: asExperiment, of: experimentsOf, with: withExperiments } = experimentList

const ReservedIds: ReadonlySet<string> = new Set(['__proto__', 'constructor', 'prototype'])

export function experimentKeyProblem(key: string, others: readonly string[]): string | null {
  if (key === '') return 'An experiment needs a key.'
  if (!ExperimentKeyPattern.test(key)) return 'Use lower-case letters and digits, with _ or - between words.'
  if (key.length > ExperimentKeyMax) return `At most ${ExperimentKeyMax} characters: it is reported as exp_${key}.`
  if (ReservedIds.has(key)) return `${key} cannot be a key: a publish could never change what is kept under it.`
  if (others.includes(key)) return `Another experiment has the key ${key}. Each key is used once.`
  return null
}

export function variantProblem(variant: string, others: readonly string[]): string | null {
  if (variant === '') return 'An arm needs a variant.'
  if (!ExperimentKeyPattern.test(variant)) return 'Use lower-case letters and digits, with _ or - between words.'
  if (variant.length > VariantMax) return `At most ${VariantMax} characters.`
  if (ReservedIds.has(variant)) return `${variant} cannot be a variant.`
  if (others.includes(variant)) return `Another arm has the variant ${variant}. Each is used once.`
  return null
}

/**
 * Whether `key` was published before in a version the draft was not made from. A key ever
 * published stays a RevenueCat attribute on the customers who were in it, for good, so it is
 * reused only for the same test. `ever` lists every key ever published, and `published` the keys
 * of the draft's own version.
 */
export const isRetiredKey = (key: string, ever: readonly string[], published: readonly string[]): boolean =>
  ever.includes(key) && !published.includes(key)

const range = (min: number, max: number): Range => ({ min, max })

/**
 * Builds a new experiment, off, with a control and a test arm split 50/50. Nothing is
 * assigned until it is on.
 */
export const newExperiment = (taken: string[]): DraftExperiment => ({
  key: freeId('new-test', taken),
  enabled: false,
  arms: [
    { variant: 'control', percent: range(0, 50) },
    { variant: 'test', percent: range(50, 100) },
  ],
})

/**
 * Copies `experiment` under a free key made from its own, to go after it. The copy is off,
 * since it is a new test.
 */
export const duplicateExperiment = (experiment: DraftExperiment, taken: string[]): DraftExperiment => ({
  ...structuredClone(experiment),
  key: copyId(experiment.key, taken),
  enabled: false,
})

export const rawArms = (experiment: JsonObject): unknown[] => (Array.isArray(experiment.arms) ? experiment.arms : [])

const numberOr = (value: unknown, fallback: number): number =>
  typeof value === 'number' && Number.isFinite(value) ? value : fallback

/**
 * Returns the range of `arm`. A range that does not parse counts as the whole 100.
 */
export function rangeOf(arm: unknown): Range {
  const percent = isObject(arm) && isObject(arm.percent) ? arm.percent : {}
  return range(numberOr(percent.min, 0), numberOr(percent.max, Buckets))
}

export const variantOf = (arm: unknown): string => (isObject(arm) && typeof arm.variant === 'string' ? arm.variant : '')

const sizeOf = (value: unknown): number => (isObject(value) ? Object.keys(value).length : 0)

/**
 * Whether `arm` changes nothing: no overrides and no promo patches. Such an arm is the control.
 */
export const isControl = (arm: unknown): boolean =>
  !isObject(arm) || (sizeOf(arm.overrides) === 0 && sizeOf(arm.promos) === 0)

/**
 * Returns `arms` with each range set to `ranges` in order. Arms beyond `ranges` are kept unchanged.
 */
const withRanges = (arms: unknown[], ranges: Range[]): unknown[] =>
  arms.map((arm, index) => {
    const next = ranges[index]
    return next === undefined || !isObject(arm) ? arm : { ...arm, percent: next }
  })

/**
 * Splits the 100 into `n` ranges as even as whole buckets allow. The last ones take the remainder.
 */
export function evenRanges(n: number): Range[] {
  if (n <= 0) return []
  const size = Math.floor(Buckets / n)
  const extra = Buckets - size * n
  const ranges: Range[] = []
  let at = 0
  for (let index = 0; index < n; index++) {
    const width = size + (index >= n - extra ? 1 : 0)
    ranges.push(range(at, at + width))
    at += width
  }
  return ranges
}

/**
 * A split the form offers in one click: its name and its widths, which add up to 100.
 */
export type Preset = { label: string; widths: number[] }

export const Presets: Preset[] = [
  { label: '50/50', widths: [50, 50] },
  { label: '33/33/34', widths: [33, 33, 34] },
  { label: '10/90', widths: [10, 90] },
]

const rangesOf = (widths: number[]): Range[] => {
  let at = 0
  return widths.map((width) => {
    const next = range(at, at + width)
    at += width
    return next
  })
}

/**
 * Splits `arms` as `preset` says. Uses as many arms as the preset has widths, and adds the missing
 * ones as controls under free variants. Returns null when there are more arms than widths: a preset
 * never removes an arm.
 */
export function applyPreset(arms: unknown[], preset: Preset): unknown[] | null {
  if (arms.length > preset.widths.length) return null
  const taken = arms.map(variantOf)
  const added: unknown[] = []
  for (let index = arms.length; index < preset.widths.length; index++) {
    const variant = freeId(index === 0 ? 'control' : `arm-${index + 1}`, [...taken, ...added.map(variantOf)])
    added.push({ variant, percent: range(0, 1) })
  }
  return withRanges([...arms, ...added], rangesOf(preset.widths))
}

export const splitEvenly = (arms: unknown[]): unknown[] => withRanges(arms, evenRanges(arms.length))

const clamp = (value: number, low: number, high: number): number => Math.min(high, Math.max(low, value))

/**
 * Returns `arms` with one bound of the arm at `index` set to `value`, kept valid. The value is a
 * whole number inside 0 to 100 and the arm keeps at least one bucket. A neighbour that shared the
 * bound, or that the new bound runs into, moves with it while it keeps at least one bucket of its
 * own. Ranges never overlap after an edit.
 */
export function setBound(arms: unknown[], index: number, bound: 'min' | 'max', value: number): unknown[] {
  const ranges = arms.map(rangeOf)
  const own = ranges[index]
  if (own === undefined || !Number.isFinite(value)) return arms
  const next = ranges.map((each) => ({ ...each }))
  const self = next[index] as Range
  const before = next[index - 1]
  const after = next[index + 1]
  const whole = Math.round(value)
  if (bound === 'max') {
    const ceiling = after === undefined ? Buckets : after.max - 1
    self.max = clamp(whole, self.min + 1, ceiling)
    if (after !== undefined && (after.min === own.max || after.min < self.max)) after.min = self.max
  } else {
    const floor = before === undefined ? 0 : before.min + 1
    self.min = clamp(whole, floor, self.max - 1)
    if (before !== undefined && (before.max === own.min || before.max > self.min)) before.max = self.min
  }
  return withRanges(arms, next)
}

/**
 * A stretch of the 100 buckets as the bar draws it: an arm's range, or a gap that is in no arm.
 */
export type Segment = { min: number; max: number; arm: number | null }

/**
 * Builds the bar of `arms`: each arm's range clamped to the 100 in bucket order, and each gap
 * between them as a segment in no arm. Ranges that overlap (a draft that does not pass) are
 * drawn where they start.
 */
export function segmentsOf(arms: unknown[]): Segment[] {
  const ordered = arms
    .map((arm, index) => ({ ...rangeOf(arm), arm: index }))
    .map((each) => ({ ...each, min: clamp(each.min, 0, Buckets), max: clamp(each.max, 0, Buckets) }))
    .filter((each) => each.max > each.min)
    .sort((a, b) => a.min - b.min)
  const segments: Segment[] = []
  let at = 0
  for (const each of ordered) {
    const min = Math.max(each.min, at)
    if (min > at) segments.push({ min: at, max: min, arm: null })
    if (each.max > min) segments.push({ min, max: each.max, arm: each.arm })
    at = Math.max(at, each.max)
  }
  if (at < Buckets) segments.push({ min: at, max: Buckets, arm: null })
  return segments
}

export const unassigned = (arms: unknown[]): number =>
  segmentsOf(arms)
    .filter((segment) => segment.arm === null)
    .reduce((total, segment) => total + segment.max - segment.min, 0)

/**
 * Builds a new arm to go after `arms`: a control over every bucket after the last arm's range, so
 * the ranges still ascend without overlapping. Returns null when the last arm already reaches
 * bucket 99. No bucket is left after it, so an arm can be added only once one is freed.
 */
export function newArm(arms: unknown[]): JsonObject | null {
  const last = arms.length === 0 ? 0 : Math.max(...arms.map((arm) => rangeOf(arm).max))
  if (last >= Buckets) return null
  const variant = freeId(arms.length === 0 ? 'control' : `arm-${arms.length + 1}`, arms.map(variantOf))
  return { variant, percent: range(Math.max(0, last), Buckets) }
}

/**
 * Returns the keys a new or duplicated experiment may not take: the draft's, and
 * every key ever published.
 */
export const takenKeys = (draftKeys: readonly string[], everKeys: readonly string[]): string[] => [
  ...new Set([...draftKeys, ...everKeys]),
]

export const armOverrides = (arm: unknown): JsonObject =>
  isObject(arm) && isObject(arm.overrides) ? arm.overrides : {}

export const armPromos = (arm: unknown): Record<string, JsonObject> => {
  const promos = isObject(arm) && isObject(arm.promos) ? arm.promos : {}
  return Object.fromEntries(Object.entries(promos).map(([id, patch]) => [id, isObject(patch) ? patch : {}])) as Record<
    string,
    JsonObject
  >
}

/**
 * Returns `arm` with its `field` map set to `value`. Removes the key when the map is empty.
 */
export function withArmMap(arm: JsonObject, field: 'overrides' | 'promos', value: JsonObject): JsonObject {
  const next = { ...arm }
  if (Object.keys(value).length === 0) delete next[field]
  else next[field] = value
  return next
}

/**
 * Returns the publish check's warnings (`draftWarnings`) that concern the experiment `key` at
 * `index`. Includes its own, at its path, and those of a later experiment that names it as the
 * earlier of two that may meet, so a warning about two experiments shows on both.
 */
export function warningsFor<T extends { path: string; message: string }>(
  warnings: readonly T[],
  index: number,
  key: string,
): T[] {
  const at = `experiments.${index}`
  return warnings.filter(
    (warning) =>
      warning.path === at ||
      warning.path.startsWith(`${at}.`) ||
      (warning.path.startsWith('experiments.') && warning.message.includes(` and ${key} may share installs`)),
  )
}

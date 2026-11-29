import type { RcSegmentOption } from '../../lib/revenuecat-charts'

/**
 * The RevenueCat subscriber attribute the app sets for an experiment's arm.
 */
export const attributeOf = (key: string): string => `exp_${key}`

const normalised = (text: string): string => text.trim().toLowerCase()

/**
 * The last word of `text`, after the last `:`, `.` or `/`, with any `$` or brackets round it: how a
 * custom attribute may be namespaced in an id (`custom_attribute:exp_flyer`, `attributes.exp_flyer`).
 */
const lastWord = (text: string): string =>
  normalised(text.split(/[:./]/).at(-1) ?? '').replace(/^[$[{(]+|[\]})]+$/g, '')

/**
 * The display name with a trailing note in brackets dropped, as `exp_flyer (Custom attribute)`.
 */
const bareName = (text: string): string => normalised(text.replace(/\s*\([^)]*\)\s*$/, ''))

/**
 * The segment of a chart's options that splits by `key`'s attribute `exp_<key>`, or null. Whether
 * RevenueCat offers a custom attribute as a segment over REST, and under what id, is not confirmed
 * (docs/api.md, "Results"), so this matches in order of trust: an id that is the attribute, a display
 * name that is, then an id or a display name whose last word is. A word must match whole, so
 * `exp_flyer` never matches `exp_flyer2` or `xexp_flyer`.
 */
export function matchExperimentSegment(options: RcSegmentOption[], key: string): RcSegmentOption | null {
  const attribute = attributeOf(key)
  const rules: ((option: RcSegmentOption) => boolean)[] = [
    (option) => normalised(option.id) === attribute,
    (option) => bareName(option.displayName) === attribute,
    (option) => lastWord(option.id) === attribute,
    (option) => lastWord(bareName(option.displayName)) === attribute,
  ]
  for (const rule of rules) {
    const found = options.find(rule)
    if (found !== undefined) return found
  }
  return null
}

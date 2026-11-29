import type { RcSegmentOption } from '../../lib/revenuecat-charts'

/**
 * Names the RevenueCat subscriber attribute the app sets for an experiment's arm.
 */
export const attributeOf = (key: string): string => `exp_${key}`

const normalised = (text: string): string => text.trim().toLowerCase()

/**
 * Returns the last word of `text`: the part after the last `:`, `.` or `/`, without any `$` or
 * brackets round it. A custom attribute may be namespaced this way in an id
 * (`custom_attribute:exp_flyer`, `attributes.exp_flyer`).
 */
const lastWord = (text: string): string =>
  normalised(text.split(/[:./]/).at(-1) ?? '').replace(/^[$[{(]+|[\]})]+$/g, '')

/**
 * Returns the display name without a trailing note in brackets, as in `exp_flyer
 * (Custom attribute)`.
 */
const bareName = (text: string): string => normalised(text.replace(/\s*\([^)]*\)\s*$/, ''))

/**
 * Finds the segment in a chart's options that splits by `key`'s attribute `exp_<key>`, or null. It
 * is not confirmed whether RevenueCat offers a custom attribute as a segment over REST, or under
 * what id, so this matches in order of trust: an id equal to the attribute, a display name equal to
 * it, then an id or a display name whose last word equals it. A word must match whole, so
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

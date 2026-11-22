import { OverrideFields, overrideLeaf, type Placement, PlacementStyles, Placements } from '@pocketvcr/shared'
import { conditionsOf } from './condition-draft'
import { isObject, type JsonObject } from './json'

/**
 * The condition overrides of the draft, `overrides` (docs/api.md, "Targeting"): for each leaf, a value
 * per condition, and the first condition in the conditions' order that matches wins. An object in the
 * document, so a publish sends a removed override as `null` (`publishBody`).
 */

/** A leaf an override can set: a placement's switch, or its style when it has styles. */
export type Leaf = { path: string; placement: Placement; field: 'enabled' | 'style' }

/** The path of [placement]'s [field]. */
export const leafPath = (placement: Placement, field: 'enabled' | 'style'): string =>
  `store.placements.${placement}.${field}`

/** Every leaf an override or an arm can set, placement by placement: the switch, then the style. */
export const Leaves: Leaf[] = Placements.flatMap((placement) =>
  OverrideFields.filter((field) => field === 'enabled' || PlacementStyles[placement].length > 0).map((field) => ({
    path: leafPath(placement, field),
    placement,
    field,
  })),
)

/** The `overrides` of [document] as an object, or empty. */
export const overridesOf = (document: JsonObject): JsonObject =>
  isObject(document.overrides) ? document.overrides : {}

/** One override of a leaf: the condition it is for and the value while that condition matches. */
export type LeafOverride = { conditionId: string; value: unknown }

/**
 * The overrides of the leaf [path] in [document], in the conditions' order, which is the order they
 * are tried in; one for a condition not in the list comes last (the publish check refuses it).
 */
export function overridesAt(document: JsonObject, path: string): LeafOverride[] {
  const byCondition = overridesOf(document)[path]
  if (!isObject(byCondition)) return []
  const order = conditionsOf(document).map(({ id }) => id)
  const rank = (id: string) => {
    const at = order.indexOf(id)
    return at === -1 ? order.length : at
  }
  return Object.entries(byCondition)
    .map(([conditionId, value]) => ({ conditionId, value }))
    .sort((a, b) => rank(a.conditionId) - rank(b.conditionId))
}

/**
 * [document] with the override of the leaf [path] for [conditionId] set to [value], or removed when
 * [value] is undefined; a leaf left with no override is removed whole.
 */
export function withOverride(document: JsonObject, path: string, conditionId: string, value: unknown): JsonObject {
  const overrides = { ...overridesOf(document) }
  const byCondition = { ...(isObject(overrides[path]) ? overrides[path] : {}) }
  if (value === undefined) delete byCondition[conditionId]
  else byCondition[conditionId] = value
  if (Object.keys(byCondition).length === 0) delete overrides[path]
  else overrides[path] = byCondition
  return { ...document, overrides }
}

/** The value a new override of [leaf] starts at: the switch off, or the placement's first style. */
export const firstValue = (leaf: Leaf): unknown =>
  leaf.field === 'enabled' ? false : (PlacementStyles[leaf.placement][0] ?? '')

/** The anchor of [placement]'s card on the placements screen, for a link to its overrides. */
export const placementAnchor = (placement: Placement): string => `placement-${placement}`

/** The anchor of the placement the leaf [path] is on, or null when it is not a leaf. */
export function placementOfPath(path: string): string | null {
  const leaf = overrideLeaf(path)
  return leaf === null ? null : placementAnchor(leaf.placement)
}

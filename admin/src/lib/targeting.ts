import { overrideLeaf, type Placement } from '@pocketvcr/shared'
import { isObject, type JsonObject } from './json'
import { promosOf } from './promo-draft'

/**
 * What of the stored document's targeting (docs/api.md, "Targeting") can change what a placement
 * shows, for the overview, which reads the base document. The editors of conditions and experiments,
 * and the simulator, are milestone 7c; until then the JSON tab edits them and this only names them.
 */

const listOf = (value: unknown): unknown[] => (Array.isArray(value) ? value : [])
const strings = (value: unknown): string[] => listOf(value).filter((each): each is string => typeof each === 'string')

/** The promo ids of [document] that show on [placement]. */
const promosOn = (document: JsonObject, placement: Placement): Set<string> =>
  new Set(
    promosOf(document)
      .filter((promo) => strings(promo.placements).includes(placement))
      .map(({ id }) => id),
  )

/**
 * One line for each part of [document]'s targeting that can change what [placement] shows: a
 * condition override of one of its fields, an experiment whose arms set one of its fields or patch a
 * promo on it, and a promo on it shown only where its conditions match. Empty when nothing can.
 */
export function placementTargeting(document: JsonObject, placement: Placement): string[] {
  const lines: string[] = []
  const overrides = isObject(document.overrides) ? document.overrides : {}
  for (const [path, byCondition] of Object.entries(overrides)) {
    if (overrideLeaf(path)?.placement !== placement || !isObject(byCondition)) continue
    const field = path.slice(path.lastIndexOf('.') + 1)
    lines.push(`Its ${field} is overridden for ${Object.keys(byCondition).join(', ')}`)
  }
  const promos = promosOn(document, placement)
  for (const experiment of listOf(document.experiments)) {
    if (!isObject(experiment) || typeof experiment.key !== 'string') continue
    const touches = listOf(experiment.arms).some((arm) => {
      if (!isObject(arm)) return false
      const leaves = Object.keys(isObject(arm.overrides) ? arm.overrides : {})
      const patched = Object.keys(isObject(arm.promos) ? arm.promos : {})
      return leaves.some((path) => overrideLeaf(path)?.placement === placement) || patched.some((id) => promos.has(id))
    })
    if (touches) lines.push(`${experiment.enabled === false ? 'Experiment (off)' : 'Experiment'} ${experiment.key}`)
  }
  for (const promo of promosOf(document)) {
    const conditions = strings(promo.conditionIds)
    if (promos.has(promo.id) && conditions.length > 0) lines.push(`Promo ${promo.id} only for ${conditions.join(', ')}`)
  }
  return lines
}

/** Whether [document] holds any conditions, overrides or experiments. */
export function hasTargeting(document: JsonObject): boolean {
  return (
    listOf(document.conditions).length > 0 ||
    (isObject(document.overrides) && Object.keys(document.overrides).length > 0) ||
    listOf(document.experiments).length > 0
  )
}

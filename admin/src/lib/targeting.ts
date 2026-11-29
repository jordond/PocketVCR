import { overrideLeaf, type Placement } from '@pocketvcr/shared'
import { isObject, type JsonObject } from './json'
import { promosOf } from './promo-draft'

/*
 * Finds the parts of the stored document's targeting that can change what a placement shows. The
 * overview uses it over the base document. Each condition and experiment is named, so the overview
 * can link to the screen that edits it.
 */

/**
 * Thing a line names: a condition by its id, an experiment by its key, a promo by its id.
 */
export type TargetingName =
  | { kind: 'condition'; id: string }
  | { kind: 'experiment'; key: string }
  | { kind: 'promo'; id: string }

/**
 * One thing that can change a placement: the words, then the names they refer to.
 */
export type TargetingLine = { text: string; names: TargetingName[] }

/**
 * Formats `line` as one line of text, as the overview showed it before it linked the names.
 */
export const lineText = (line: TargetingLine): string =>
  `${line.text} ${line.names.map((name) => (name.kind === 'experiment' ? name.key : name.id)).join(', ')}`

const listOf = (value: unknown): unknown[] => (Array.isArray(value) ? value : [])
const strings = (value: unknown): string[] => listOf(value).filter((each): each is string => typeof each === 'string')

const promosOn = (document: JsonObject, placement: Placement): Set<string> =>
  new Set(
    promosOf(document)
      .filter((promo) => strings(promo.placements).includes(placement))
      .map(({ id }) => id),
  )

/**
 * Returns one line for each part of `document`'s targeting that can change what `placement`
 * shows: a condition override of one of its fields, an experiment whose arms set one of its
 * fields or patch a promo on it, and a promo on it shown only where its conditions match. Returns
 * none when nothing can.
 */
export function placementTargeting(document: JsonObject, placement: Placement): TargetingLine[] {
  const lines: TargetingLine[] = []
  const conditionNames = (ids: string[]): TargetingName[] => ids.map((id) => ({ kind: 'condition', id }))
  const overrides = isObject(document.overrides) ? document.overrides : {}
  for (const [path, byCondition] of Object.entries(overrides)) {
    if (overrideLeaf(path)?.placement !== placement || !isObject(byCondition)) continue
    const field = path.slice(path.lastIndexOf('.') + 1)
    lines.push({ text: `Its ${field} is overridden for`, names: conditionNames(Object.keys(byCondition)) })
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
    if (touches) {
      lines.push({
        text: experiment.enabled === false ? 'Experiment (off)' : 'Experiment',
        names: [{ kind: 'experiment', key: experiment.key }],
      })
    }
  }
  for (const promo of promosOf(document)) {
    const conditions = strings(promo.conditionIds)
    if (promos.has(promo.id) && conditions.length > 0) {
      lines.push({ text: `Promo ${promo.id} only for`, names: conditionNames(conditions) })
    }
  }
  return lines
}

export function hasTargeting(document: JsonObject): boolean {
  return (
    listOf(document.conditions).length > 0 ||
    (isObject(document.overrides) && Object.keys(document.overrides).length > 0) ||
    listOf(document.experiments).length > 0
  )
}

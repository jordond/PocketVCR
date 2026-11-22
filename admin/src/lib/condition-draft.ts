import { ConditionIdPattern } from '@pocketvcr/shared'
import { isObject, type JsonObject } from './json'
import { freeId, rawPromos } from './promo-draft'

/**
 * The conditions of the draft, `conditions`, as the conditions screen edits them (docs/api.md,
 * "Targeting"). A condition is kept as the JSON object it is, so a field the form does not know is
 * carried as it was. The list's order is the overrides' priority: for each leaf, the first condition
 * that matches wins.
 */
export type DraftCondition = JsonObject & { id: string }

/** The `conditions` list of [document] as it is, every entry in its place. */
export const rawConditions = (document: JsonObject): unknown[] =>
  Array.isArray(document.conditions) ? document.conditions : []

/** [item] as a condition the form can edit: an object with a string id. Null for anything else. */
export const asCondition = (item: unknown): DraftCondition | null =>
  isObject(item) && typeof item.id === 'string' ? (item as DraftCondition) : null

/** The conditions of [document] the form can read, in their order. */
export const conditionsOf = (document: JsonObject): DraftCondition[] =>
  rawConditions(document).flatMap((item) => {
    const condition = asCondition(item)
    return condition === null ? [] : [condition]
  })

/** The conditions of [document] as a picker offers them: id and label, in their order. */
export const conditionChoices = (document: JsonObject): { id: string; label: string }[] =>
  conditionsOf(document).map((condition) => ({
    id: condition.id,
    label: typeof condition.label === 'string' ? condition.label : '',
  }))

/** [document] with its conditions list replaced by [conditions]. */
export const withConditions = (document: JsonObject, conditions: unknown[]): JsonObject => ({
  ...document,
  conditions,
})

/** The ids an object key cannot be: the merge skips them, so an entry under one could never change again. */
const ReservedIds: ReadonlySet<string> = new Set(['__proto__', 'constructor', 'prototype'])

/** What is wrong with [id] for a condition among [others] (the other conditions' ids), or null. */
export function conditionIdProblem(id: string, others: readonly string[]): string | null {
  if (id === '') return 'A condition needs an id.'
  if (!ConditionIdPattern.test(id)) return 'Use lower-case letters and digits, with single hyphens between words.'
  if (ReservedIds.has(id)) return `${id} cannot be an id: a publish could never change what is kept under it.`
  if (others.includes(id)) return `Another condition has the id ${id}. Each id is used once.`
  return null
}

/** A new condition with no criteria, which matches everyone until one is given. */
export const newCondition = (taken: string[]): DraftCondition => ({
  id: freeId('new-condition', taken),
  label: 'New condition',
  criteria: {},
})

/** A copy of [condition] under a free id made from its own, to go after it. */
export function duplicateCondition(condition: DraftCondition, taken: string[]): DraftCondition {
  const base = condition.id.replace(/-copy(?:-\d+)?$/, '')
  const label = typeof condition.label === 'string' ? `${condition.label} (copy)` : 'Copy'
  return { ...structuredClone(condition), id: freeId(`${base}-copy`, taken), label }
}

/** Where a condition is named: by the promos, the override leaves and the experiments of the draft. */
export type ConditionUsage = {
  promos: { index: number; id: string }[]
  overrides: string[]
  experiments: { index: number; key: string }[]
}

const strings = (value: unknown): string[] =>
  Array.isArray(value) ? value.filter((each): each is string => typeof each === 'string') : []

/** Where [document] names the condition [id]. */
export function conditionUsage(document: JsonObject, id: string): ConditionUsage {
  const promos = rawPromos(document).flatMap((item, index) =>
    isObject(item) && strings(item.conditionIds).includes(id)
      ? [{ index, id: typeof item.id === 'string' ? item.id : `#${index + 1}` }]
      : [],
  )
  const overrides = Object.entries(isObject(document.overrides) ? document.overrides : {})
    .filter(([, byCondition]) => isObject(byCondition) && Object.hasOwn(byCondition, id))
    .map(([path]) => path)
  const experiments = (Array.isArray(document.experiments) ? document.experiments : []).flatMap((item, index) =>
    isObject(item) && strings(item.conditionIds).includes(id)
      ? [{ index, key: typeof item.key === 'string' ? item.key : `#${index + 1}` }]
      : [],
  )
  return { promos, overrides, experiments }
}

/** Whether [usage] names anything. */
export const isUsed = (usage: ConditionUsage): boolean =>
  usage.promos.length + usage.overrides.length + usage.experiments.length > 0

/** [usage] in words, one line a kind, for the refusal of a delete. */
export function usageLines(usage: ConditionUsage): string[] {
  const lines: string[] = []
  if (usage.promos.length > 0) lines.push(`Promos: ${usage.promos.map(({ id }) => id).join(', ')}`)
  if (usage.overrides.length > 0) lines.push(`Overrides: ${usage.overrides.join(', ')}`)
  if (usage.experiments.length > 0) lines.push(`Experiments: ${usage.experiments.map(({ key }) => key).join(', ')}`)
  return lines
}

const renamed = (ids: unknown, from: string, to: string): unknown =>
  Array.isArray(ids) ? ids.map((each) => (each === from ? to : each)) : ids

/**
 * [document] with the condition at [index] given the id [to]. When it is the only condition with its
 * id, every reference to that id in the draft is rewritten too: a promo's and an experiment's
 * `conditionIds`, and the overrides' condition keys, which keep their place. When another condition
 * has the same id (a draft the JSON tab left so), only this entry is renamed and the references stay,
 * since they cannot be told apart. With [keepBuckets], a percent criterion that buckets by the id (no
 * seed of its own) is given the old id as its seed, so no install moves in or out of the slice.
 */
export function renameCondition(document: JsonObject, index: number, to: string, keepBuckets: boolean): JsonObject {
  const list = rawConditions(document)
  const target = asCondition(list[index])
  if (target === null || target.id === to) return document
  const from = target.id
  const conditions = list.map((item, at) => {
    const condition = asCondition(item)
    if (condition === null || at !== index) return item
    const criteria = isObject(condition.criteria) ? condition.criteria : undefined
    const percent = criteria !== undefined && isObject(criteria.percent) ? criteria.percent : undefined
    const pinned =
      keepBuckets && percent !== undefined && percent.seed === undefined
        ? { ...criteria, percent: { ...percent, seed: from } }
        : criteria
    return { ...condition, id: to, ...(pinned === undefined ? {} : { criteria: pinned }) }
  })
  const shared = list.some((item, at) => at !== index && asCondition(item)?.id === from)
  if (shared) return withConditions(document, conditions)
  const store = isObject(document.store) ? document.store : undefined
  const promos = rawPromos(document).map((item) =>
    isObject(item) && Array.isArray(item.conditionIds)
      ? { ...item, conditionIds: renamed(item.conditionIds, from, to) }
      : item,
  )
  const next: JsonObject = { ...document, conditions }
  if (store !== undefined && Array.isArray(store.promos)) next.store = { ...store, promos }
  if (isObject(document.overrides)) {
    next.overrides = Object.fromEntries(
      Object.entries(document.overrides).map(([path, byCondition]) => [
        path,
        isObject(byCondition)
          ? Object.fromEntries(Object.entries(byCondition).map(([id, value]) => [id === from ? to : id, value]))
          : byCondition,
      ]),
    )
  }
  if (Array.isArray(document.experiments)) {
    next.experiments = document.experiments.map((item) =>
      isObject(item) && Array.isArray(item.conditionIds)
        ? { ...item, conditionIds: renamed(item.conditionIds, from, to) }
        : item,
    )
  }
  return next
}

/**
 * [document] without the condition at [index], or null when the condition is still named anywhere:
 * a delete is refused while it is used, since a name left dangling fails the publish check, and the
 * operator decides what each user of it does instead.
 */
export function deleteCondition(document: JsonObject, index: number): JsonObject | null {
  const list = rawConditions(document)
  const condition = asCondition(list[index])
  if (condition !== null && isUsed(conditionUsage(document, condition.id))) return null
  return withConditions(
    document,
    list.filter((_, at) => at !== index),
  )
}

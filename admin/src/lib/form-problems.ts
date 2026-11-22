import type { Problem } from './draft'
import { isObject, type JsonObject } from './json'

/**
 * Where a form shows each problem the publish check finds (docs/admin.md, "The draft"). A form names
 * its slots, the paths its fields show a problem at; each slot takes the first problem at its path (or
 * under it, for a list field such as `locales`, whose problems are at `locales.0`). Every problem no
 * slot took is the form's to show as it is, with its path, so none is shown nowhere.
 */

/** A path a field shows a problem at: exactly, or anywhere under it with [under]. */
export type Slot = { path: string; under?: boolean }

export type PlacedProblems = {
  /** The message the field at [path] shows, if a problem was placed there. */
  at: (path: string) => string | undefined
  /** The problems within the form that no field shows. */
  rest: Problem[]
}

/** The problems at [within] or under it, placed in [slots], the rest left over. */
export function placeProblems(problems: readonly Problem[], within: string, slots: readonly Slot[]): PlacedProblems {
  const all = problems.filter((problem) => problem.path === within || problem.path.startsWith(`${within}.`))
  const placed = new Map<string, string>()
  const used = new Set<Problem>()
  for (const slot of slots) {
    const found = all.find(
      (problem) =>
        !used.has(problem) &&
        (problem.path === slot.path || (slot.under === true && problem.path.startsWith(`${slot.path}.`))),
    )
    if (found === undefined) continue
    used.add(found)
    placed.set(slot.path, found.message)
  }
  return { at: (path) => placed.get(path), rest: all.filter((problem) => !used.has(problem)) }
}

const exact = (path: string): Slot => ({ path })
const under = (path: string): Slot => ({ path, under: true })

/** The slots of the condition [condition] at `conditions.<index>`, as its form draws its fields. */
export function conditionSlots(index: number, condition: JsonObject): Slot[] {
  const at = `conditions.${index}`
  const criteria = `${at}.criteria`
  const fields = isObject(condition.criteria) ? condition.criteria : {}
  const percent = isObject(fields.percent)
    ? [
        exact(`${criteria}.percent.min`),
        exact(`${criteria}.percent.max`),
        exact(`${criteria}.percent.seed`),
        exact(`${criteria}.percent`),
      ]
    : []
  return [
    exact(`${at}.id`),
    exact(`${at}.label`),
    exact(`${at}.description`),
    exact(criteria),
    under(`${criteria}.platforms`),
    exact(`${criteria}.minVersion`),
    exact(`${criteria}.maxVersion`),
    exact(`${criteria}.minBuild`),
    exact(`${criteria}.maxBuild`),
    exact(`${criteria}.member`),
    under(`${criteria}.locales`),
    ...percent,
    exact(`${criteria}.from`),
    exact(`${criteria}.to`),
    under(`${criteria}.installs`),
  ]
}

/**
 * The slots of the experiment [experiment] at `experiments.<index>`, as its form draws its fields:
 * its own, its key, the switch and the audience, then each arm's, with a slot for each leaf it sets
 * and each field of each promo it patches that the form draws ([patchFields]).
 */
export function experimentSlots(index: number, experiment: JsonObject, patchFields: readonly string[]): Slot[] {
  const at = `experiments.${index}`
  const arms = Array.isArray(experiment.arms) ? experiment.arms : []
  return [
    exact(at),
    exact(`${at}.key`),
    exact(`${at}.enabled`),
    under(`${at}.conditionIds`),
    exact(`${at}.arms`),
    ...arms.flatMap((arm, armIndex) => {
      const armAt = `${at}.arms.${armIndex}`
      const object = isObject(arm) ? arm : {}
      const overrides = isObject(object.overrides) ? Object.keys(object.overrides) : []
      const promos = isObject(object.promos) ? object.promos : {}
      return [
        exact(armAt),
        exact(`${armAt}.variant`),
        exact(`${armAt}.percent.min`),
        exact(`${armAt}.percent.max`),
        exact(`${armAt}.percent`),
        exact(`${armAt}.overrides`),
        ...overrides.map((path) => under(`${armAt}.overrides.${path}`)),
        exact(`${armAt}.promos`),
        ...Object.entries(promos).flatMap(([id, patch]) => [
          exact(`${armAt}.promos.${id}`),
          ...Object.keys(isObject(patch) ? patch : {})
            .filter((field) => patchFields.includes(field))
            .map((field) => under(`${armAt}.promos.${id}.${field}`)),
        ]),
      ]
    }),
  ]
}

import { type AdminProblem, checkForPublish } from '@pocketvcr/shared'
import { isObject, type JsonObject, sameJson, unionKeys } from './json'

/*
 * Pure parts of the editor's one draft of the stored document. They work out what changed against
 * the document the draft was read from, what a publish sends, how to carry a draft over a version
 * published since, and what the publish check says about it.
 */

/**
 * One line of a diff. Holds the path as displayed (`store.promos[horror-launch].tag`) and the
 * two values. For an item added to a list with ids, `note` gives its position and the items it
 * is now shown before.
 */
export type Change = { path: string; before: unknown; after: unknown; note?: string }

/**
 * Returns the field that names an item of the list at `path`: `key` for an experiment, `variant`
 * for an arm, `id` for anything else (a promo, a condition).
 */
export function idFieldAt(path: string): string {
  if (path === 'experiments') return 'key'
  if (/^experiments\[[^\]]*\]\.arms$/.test(path)) return 'variant'
  return 'id'
}

/**
 * Returns the names of a list whose items are objects each named by `field`, all different, or null
 * for any other value. Promos and conditions are named by id, experiments by key. A diff and a
 * rebase match items by that name.
 */
function idsOf(value: unknown, field = 'id'): string[] | null {
  if (!Array.isArray(value)) return null
  const ids: string[] = []
  for (const item of value) {
    if (!isObject(item) || typeof item[field] !== 'string') return null
    ids.push(item[field])
  }
  return new Set(ids).size === ids.length ? ids : null
}

const byId = (list: unknown[], id: string, field = 'id'): unknown =>
  list.find((item) => isObject(item) && item[field] === id)

const child = (path: string, key: string): string => (path === '' ? key : `${path}.${key}`)

/**
 * Sections a diff lists entry by entry even when the base does not have them yet (nothing
 * published): the document, `store`, `store.placements` and `store.promos`.
 */
const ExpandedSections: ReadonlySet<string> = new Set([
  '',
  'store',
  'store.placements',
  'store.promos',
  'conditions',
  'overrides',
  'experiments',
])

const placementsOf = (item: unknown): string[] =>
  isObject(item) && Array.isArray(item.placements)
    ? item.placements.filter((each): each is string => typeof each === 'string')
    : []

/**
 * Describes the position of the item `id` in `list`, and the later items that share a placement
 * with it and now follow it.
 */
function standing(list: unknown[], ids: string[], id: string): string {
  const index = ids.indexOf(id)
  const its = placementsOf(list[index])
  const beaten = ids
    .slice(index + 1)
    .filter((_, at) => placementsOf(list[index + 1 + at]).some((each) => its.includes(each)))
  const position = `Position ${index + 1} of ${ids.length}.`
  return beaten.length === 0 ? position : `${position} Shown before ${beaten.join(', ')} where they share a placement.`
}

/**
 * Returns the changes from `before` to `after`. Compares objects key by key. Compares a list of
 * objects with ids item by item: an added item is one line with its position, and a removed one is
 * one line. When the ids stand in any order other than the kept ones in their old order followed by
 * the added ones, one more line gives the whole order before and after. Any other value that
 * differs is one line.
 */
export function diffDocuments(before: unknown, after: unknown, path = ''): Change[] {
  if (sameJson(before, after)) return []
  const field = idFieldAt(path)
  if (before === undefined && ExpandedSections.has(path)) {
    if (isObject(after)) return diffDocuments({}, after, path)
    if (idsOf(after, field) !== null) return diffDocuments([], after, path)
  }
  if (isObject(before) && isObject(after)) {
    return unionKeys(before, after).flatMap((key) => diffDocuments(before[key], after[key], child(path, key)))
  }
  const beforeIds = idsOf(before, field)
  const afterIds = idsOf(after, field)
  if (beforeIds !== null && afterIds !== null) {
    const list = { before: before as unknown[], after: after as unknown[] }
    const changes = [...new Set([...beforeIds, ...afterIds])].flatMap((id): Change[] => {
      const was = byId(list.before, id, field)
      const is = byId(list.after, id, field)
      if (was === undefined) {
        return [{ path: `${path}[${id}]`, before: undefined, after: is, note: standing(list.after, afterIds, id) }]
      }
      return diffDocuments(was, is, `${path}[${id}]`)
    })
    const expected = [
      ...beforeIds.filter((id) => afterIds.includes(id)),
      ...afterIds.filter((id) => !beforeIds.includes(id)),
    ]
    if (!sameJson(expected, afterIds)) changes.push({ path: `${path} (order)`, before: beforeIds, after: afterIds })
    return changes
  }
  return [{ path, before, after }]
}

/**
 * Returns `document` as the publish check would store it, with defaults filled in, or unchanged
 * when it would not pass.
 */
export function storedForm(document: JsonObject): JsonObject {
  const checked = checkForPublish(document)
  return checked.ok ? checked.config : document
}

/**
 * Returns what the review shows: the change from `base` to what publishing `draft` stores.
 * Both are in the form the publish check writes, so a field the draft cleared reads as the
 * default it is stored as.
 */
export const reviewChanges = (base: JsonObject, draft: JsonObject): Change[] =>
  diffDocuments(storedForm(base), storedForm(draft))

/**
 * Builds the `config` of the `PUT` that turns `base` into `draft`. It mirrors `mergeConfig`, which
 * merges every plain object key by key at every depth and replaces anything else. Where both sides
 * are objects, the body names only the keys that differ, at any depth. A list or a scalar that
 * changed is sent whole. A key the draft removed is sent as `null`, never left out, since a key
 * left out keeps its stored value. The publish check reads a `null` as the default.
 */
export function publishBody(base: JsonObject, draft: JsonObject): JsonObject {
  const body: JsonObject = {}
  for (const key of unionKeys(base, draft)) {
    const before = base[key]
    const after = draft[key]
    if (sameJson(before, after)) continue
    if (after === undefined) body[key] = null
    else if (isObject(before) && isObject(after)) body[key] = publishBody(before, after)
    else body[key] = after
  }
  return body
}

/**
 * Result of carrying a draft over a newer version. `clashes` lists the places both changed.
 * `deletedUnderneath` lists the items (promos, conditions, experiments) the draft edited and the
 * newer version deleted. They are left out unless kept, each by its `${path}[${id}]`
 * (`keptKey`). `orders` lists the lists both reordered differently, with each side's order. The
 * draft's order is kept.
 */
export type Rebased = {
  document: JsonObject
  clashes: string[]
  deletedUnderneath: { path: string; id: string }[]
  orders: { path: string; mine: string[]; theirs: string[] }[]
}

type Merge = Omit<Rebased, 'document'> & { keep: readonly string[] }

/**
 * Builds the name `rebase`'s `keep` uses for an item deleted underneath: its list's path and
 * its id, as in a diff.
 */
export const keptKey = (path: string, id: string): string => `${path}[${id}]`

/**
 * Carries `mine`, a draft of `base`, over `theirs`, a version published since. Applies each change
 * of the draft where it still applies: a value only one side changed takes that side's. Merges
 * objects key by key and promos id by id. Keeps the draft's order when the draft reordered them and
 * the newer version's when not, and keeps a promo only one side added in its place. Matches
 * conditions by id, experiments by key and their arms by variant, the way promos are matched by id.
 * Merges overrides, an object, path by path. Where both changed the same value differently, or both
 * reordered, keeps the draft's and names the place in `clashes`. An item the draft edited and the
 * newer version deleted stays deleted unless its `keptKey` is in `keep`, and is named in
 * `deletedUnderneath` either way.
 */
export function rebase(base: JsonObject, mine: JsonObject, theirs: JsonObject, keep: readonly string[] = []): Rebased {
  const merge: Merge = { clashes: [], deletedUnderneath: [], orders: [], keep }
  const merged = merge3(base, mine, theirs, '', merge)
  const { clashes, deletedUnderneath, orders } = merge
  return { document: isObject(merged) ? merged : {}, clashes, deletedUnderneath, orders }
}

const reordered = (ids: string[], base: string[]): boolean =>
  !sameJson(
    ids.filter((id) => base.includes(id)),
    base.filter((id) => ids.includes(id)),
  )

function merge3(base: unknown, mine: unknown, theirs: unknown, path: string, merge: Merge): unknown {
  if (sameJson(mine, base)) return theirs
  if (sameJson(theirs, base) || sameJson(mine, theirs)) return mine
  const objects = [base, mine, theirs].every((value) => value === undefined || isObject(value))
  // The editor removes some maps when their last entry goes (an override path's conditions, an
  // arm's overrides or promo patches). When one side removed such a map, it is merged as an empty
  // one: what the other side added is kept, what it removed stays removed, and a result left empty
  // is removed, as that side had it. Anywhere else a removed object against an edited one stays a
  // clash, with the removal kept, so a deleted promo or a placement put back to the app's default
  // never comes back as a fragment.
  const oneSideRemoved =
    isObject(base) && (mine === undefined) !== (theirs === undefined) && EmptiedMaps.some((map) => map.test(path))
  if (objects && ((mine !== undefined && theirs !== undefined) || oneSideRemoved)) {
    const [b, m, t] = [base, mine ?? {}, theirs ?? {}] as (JsonObject | undefined)[]
    const merged: JsonObject = {}
    for (const key of new Set([...unionKeys(b, m), ...Object.keys(t ?? {})])) {
      const value = merge3(b?.[key], m?.[key], t?.[key], child(path, key), merge)
      if (value !== undefined) merged[key] = value
    }
    return oneSideRemoved && Object.keys(merged).length === 0 ? undefined : merged
  }
  const field = idFieldAt(path)
  const [baseIds, mineIds, theirIds] = [base ?? [], mine, theirs].map((list) => idsOf(list, field))
  if (baseIds && mineIds && theirIds) {
    const lists = { base: (base ?? []) as unknown[], mine: mine as unknown[], theirs: theirs as unknown[] }
    const mineMoved = reordered(mineIds, baseIds)
    const common = (ids: string[]) => ids.filter((id) => mineIds.includes(id) && theirIds.includes(id))
    if (mineMoved && reordered(theirIds, baseIds) && !sameJson(common(mineIds), common(theirIds))) {
      merge.clashes.push(`${path} (order)`)
      merge.orders.push({ path, mine: mineIds, theirs: theirIds })
    }
    // Edited here and deleted there. The item is named, and kept only when asked.
    const deleted = mineIds.filter(
      (id) =>
        baseIds.includes(id) &&
        !theirIds.includes(id) &&
        !sameJson(byId(lists.mine, id, field), byId(lists.base, id, field)),
    )
    for (const id of deleted) {
      merge.clashes.push(`${path}[${id}]`)
      merge.deletedUnderneath.push({ path, id })
    }
    const kept = deleted.filter((id) => merge.keep.includes(keptKey(path, id)))
    const order = mergeOrder(mineMoved ? mineIds : theirIds, mineMoved ? theirIds : mineIds, baseIds).filter(
      (id) => !deleted.includes(id) || kept.includes(id),
    )
    for (const id of kept) if (!order.includes(id)) insertAfterPredecessor(order, mineIds, id)
    const items = order
      .map((id) =>
        kept.includes(id)
          ? byId(lists.mine, id, field)
          : merge3(
              byId(lists.base, id, field),
              byId(lists.mine, id, field),
              byId(lists.theirs, id, field),
              `${path}[${id}]`,
              merge,
            ),
      )
      .filter((item) => item !== undefined)
    // An experiment's arms ascend by range, as the publish check requires, whichever side's
    // order the merge kept.
    return field === 'variant' ? items.sort((a, b) => lowerBound(a) - lowerBound(b)) : items
  }
  merge.clashes.push(path)
  return mine
}

/**
 * Maps the editor removes whole when their last entry goes: one override path's map of conditions
 * (`withOverride`) and an arm's `overrides` and `promos` (`withArmMap`). A promo patch inside an
 * arm's `promos` is not one of them: one removed against one edited stays a clash.
 */
const EmptiedMaps: readonly RegExp[] = [
  /^overrides\.store\.placements\.[^.]+\.[^.]+$/,
  /^experiments\[[^\]]*\]\.arms\[[^\]]*\]\.(overrides|promos)$/,
]

/**
 * Returns the lower bound of an arm's range, or 0 when it has none that parses.
 */
const lowerBound = (arm: unknown): number =>
  isObject(arm) && isObject(arm.percent) && typeof arm.percent.min === 'number' ? arm.percent.min : 0

/**
 * Puts `id` into `order` after the nearest id before it in `source` that `order` has, or first.
 */
function insertAfterPredecessor(order: string[], source: string[], id: string) {
  const before = source
    .slice(0, source.indexOf(id))
    .reverse()
    .find((each) => order.includes(each))
  order.splice(before === undefined ? 0 : order.indexOf(before) + 1, 0, id)
}

/**
 * Returns `first`'s order, with each id that only `second` added (it is not in `base`) placed after
 * the id before it in `second`.
 */
function mergeOrder(first: string[], second: string[], base: string[]): string[] {
  const order = [...first]
  for (const id of second) {
    if (!order.includes(id) && !base.includes(id)) insertAfterPredecessor(order, second, id)
  }
  return order
}

/**
 * A problem the publish check found. `path` names the field the way a form does
 * (`store.promos.0.target`).
 */
export type Problem = { path: string; message: string }

const joinPath = (path: (string | number)[]): string => path.join('.')

/**
 * Runs the server's own publish check (`checkForPublish`) on `draft` and returns its problems,
 * or nothing when the draft would pass. `experimentKeys` lists the keys of every version
 * published, as `GET /api/config` gives them, so the cap on keys ever published is checked here
 * as the api checks it.
 */
export function draftProblems(draft: JsonObject, experimentKeys: readonly string[] = []): Problem[] {
  const checked = checkForPublish(draft, { experimentKeysEverPublished: experimentKeys })
  return checked.ok ? [] : checked.problems.map(({ path, message }) => ({ path: joinPath(path), message }))
}

/**
 * Returns the publish check's warnings for `draft`, which do not stop a publish: two experiments
 * that may share installs and change the same thing. Returns nothing while the draft does not pass.
 */
export function draftWarnings(draft: JsonObject): Problem[] {
  const checked = checkForPublish(draft)
  return checked.ok ? checked.warnings.map(({ path, message }) => ({ path: joinPath(path), message })) : []
}

const DotPathPart = /\.?([A-Za-z_$][\w$]*)|\[(\d+)\]|\["((?:[^"\\]|\\.)*)"\]/y

/**
 * Splits a dot path as zod prints one (`store.promos[1].target`, `store.placements["a
 * b"]`) into its keys.
 */
function readDotPath(text: string): (string | number)[] | null {
  const path: (string | number)[] = []
  DotPathPart.lastIndex = 0
  while (DotPathPart.lastIndex < text.length) {
    const match = DotPathPart.exec(text)
    if (match === null) return null
    if (match[1] !== undefined) path.push(match[1])
    else if (match[2] !== undefined) path.push(Number(match[2]))
    else path.push(JSON.parse(`"${match[3] ?? ''}"`) as string)
  }
  return path
}

/**
 * Returns the problems of a `400` from a publish: the api's `problems`, one by one, when it
 * sent them. An api that sends none has them only in `message`, and `problemsFromMessage`
 * reads them back out.
 *
 * The api's problems keep the check's own order, as `draftProblems` lists them. The message's order
 * differs, because zod sorts by the length of the path.
 */
export function refusedProblems(refused: { message: string; problems: readonly AdminProblem[] }): Problem[] {
  if (refused.problems.length === 0) return problemsFromMessage(refused.message)
  return refused.problems.map(({ path, message }) => ({ path: joinPath(path), message }))
}

/**
 * Reads the problems of a `400` from a publish back out of its message, which is the publish
 * check's (`✖ <message>` and, under it, `→ at <path>`). A problem with no path belongs to the
 * document. Use it only for an answer that has no `problems`.
 */
export function problemsFromMessage(message: string): Problem[] {
  const problems: Problem[] = []
  for (const line of message.split('\n')) {
    const problem = /^✖ (.*)$/.exec(line)
    if (problem !== null) {
      problems.push({ path: '', message: problem[1] ?? '' })
      continue
    }
    const at = /^\s*→ at (.+)$/.exec(line)
    const last = problems.at(-1)
    if (at !== null && last !== undefined) {
      const path = readDotPath(at[1] ?? '')
      last.path = path === null ? (at[1] ?? '') : joinPath(path)
    }
  }
  return problems.length > 0 ? problems : [{ path: '', message }]
}

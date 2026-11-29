import type { AdminStoredConfig } from '@pocketvcr/shared'
import { type Problem, type Rebased, rebase } from '../lib/draft'
import type { SavedDraft } from '../lib/draft-session'
import { isObject, type JsonObject, sameJson, withoutUndefined } from '../lib/json'

/*
 * Holds the state of the one draft: the version it was made from, the draft, and a conflict while
 * one is open. It is a reducer, so each step is a plain function of the last.
 */

/**
 * Version a draft was made from: its document and number, null while nothing is published.
 */
export type Base = { config: JsonObject; version: number | null }

/**
 * Describes a version published since the draft's base, under a draft with changes. Holds what was
 * published, the draft carried over it, and where both changed the same thing.
 */
export type Conflict = { from: Base; theirs: Base; mine: JsonObject; rebased: Rebased }

export type DraftState = {
  base: Base | null
  draft: JsonObject
  conflict: Conflict | null
  /**
   * Problems of the last refused publish, read from the api's `400`, until the next edit.
   */
  refused: Problem[]
  /**
   * Counts how often the whole draft was replaced (read, discarded, replaced from the JSON tab,
   * published, rolled back, a conflict settled). A screen that made a decision when an entry was
   * picked uses it to decide again once the draft is a different one.
   */
  generation: number
}

export type DraftAction =
  | { type: 'loaded'; stored: AdminStoredConfig; saved: SavedDraft | null }
  | { type: 'edit'; edit: (draft: JsonObject) => JsonObject }
  | { type: 'replace'; draft: JsonObject }
  | { type: 'discard' }
  | { type: 'published'; base: Base }
  | { type: 'rolled-back'; base: Base }
  | { type: 'refused'; problems: Problem[] }
  /**
   * Keeps the draft's changes over the newer version, with the items deleted underneath whose
   * `keptKey` is in `keep`.
   */
  | { type: 'keep-mine'; keep?: string[] }
  | { type: 'take-theirs' }

export const InitialDraftState: DraftState = { base: null, draft: {}, conflict: null, refused: [], generation: 0 }

const baseOf = (stored: AdminStoredConfig): Base => ({ config: stored.config, version: stored.version })

export const isDirty = (state: DraftState): boolean => state.base !== null && !sameJson(state.base.config, state.draft)

/**
 * Handles `state` meeting `theirs`, a version that is not its base. A clean draft takes it. A draft
 * with changes gets a conflict.
 */
function meet(state: DraftState, from: Base, mine: JsonObject, theirs: Base): DraftState {
  if (sameJson(from.config, mine) || sameJson(theirs.config, mine)) {
    return { ...state, base: theirs, draft: theirs.config, conflict: null }
  }
  const rebased = rebase(from.config, mine, theirs.config)
  return { ...state, base: from, draft: mine, conflict: { from, theirs, mine, rebased } }
}

export function draftReducer(state: DraftState, action: DraftAction): DraftState {
  const next = step(state, action)
  return action.type !== 'edit' && next.draft !== state.draft ? { ...next, generation: state.generation + 1 } : next
}

function step(state: DraftState, action: DraftAction): DraftState {
  switch (action.type) {
    case 'loaded': {
      const theirs = baseOf(action.stored)
      if (state.base === null) {
        const saved = action.saved
        if (saved === null) return { ...state, base: theirs, draft: theirs.config }
        const from: Base = { config: saved.base, version: saved.baseVersion }
        if (saved.baseVersion === theirs.version) return { ...state, base: theirs, draft: saved.draft }
        return meet(state, from, saved.draft, theirs)
      }
      if (state.conflict !== null) {
        if (state.conflict.theirs.version === theirs.version) return state
        return meet(state, state.conflict.from, state.conflict.mine, theirs)
      }
      if (state.base.version === theirs.version) return state
      return meet(state, state.base, state.draft, theirs)
    }
    case 'edit': {
      if (state.base === null || state.conflict !== null) return state
      const draft = withoutUndefined(action.edit(state.draft))
      return { ...state, draft: isObject(draft) ? draft : state.draft, refused: [] }
    }
    case 'replace':
      if (state.base === null || state.conflict !== null) return state
      return { ...state, draft: withoutUndefined(action.draft), refused: [] }
    case 'discard':
      return state.base === null ? state : { ...state, draft: state.base.config, refused: [] }
    case 'published':
      return { ...state, base: action.base, draft: action.base.config, conflict: null, refused: [] }
    case 'rolled-back': {
      if (state.base === null || !isDirty(state)) return { ...state, base: action.base, draft: action.base.config }
      const from = state.base
      const rebased = rebase(from.config, state.draft, action.base.config)
      // Where the rollback and the draft changed the same thing, the operator
      // chooses, as after a 409.
      if (rebased.clashes.length > 0) {
        return { ...state, conflict: { from, theirs: action.base, mine: state.draft, rebased } }
      }
      return { ...state, base: action.base, draft: rebased.document }
    }
    case 'refused':
      return { ...state, refused: action.problems }
    case 'keep-mine': {
      const conflict = state.conflict
      if (conflict === null) return state
      const kept = action.keep ?? []
      const document =
        kept.length === 0
          ? conflict.rebased.document
          : rebase(conflict.from.config, conflict.mine, conflict.theirs.config, kept).document
      return { ...state, base: conflict.theirs, draft: document, conflict: null }
    }
    case 'take-theirs':
      if (state.conflict === null) return state
      return { ...state, base: state.conflict.theirs, draft: state.conflict.theirs.config, conflict: null }
  }
}

/**
 * Returns what to keep for a reload: the draft and its base while it has changes, else nothing.
 */
export function savedOf(state: DraftState): SavedDraft | null {
  const conflict = state.conflict
  if (conflict !== null) return { baseVersion: conflict.from.version, base: conflict.from.config, draft: conflict.mine }
  if (state.base === null || !isDirty(state)) return null
  return { baseVersion: state.base.version, base: state.base.config, draft: state.draft }
}

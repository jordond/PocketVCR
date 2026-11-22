import type { AdminPublished, AdminStoredConfig } from '@pocketvcr/shared'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { createContext, type ReactNode, useCallback, useContext, useEffect, useMemo, useReducer, useState } from 'react'
import { ApiError, ApiErrorCode, publishConfig, rollbackConfig } from '../lib/api'
import { type Change, draftProblems, type Problem, problemsFromMessage, publishBody, reviewChanges } from '../lib/draft'
import { readSavedDraft, writeSavedDraft } from '../lib/draft-session'
import type { JsonObject } from '../lib/json'
import { idProblems, promosOf } from '../lib/promo-draft'
import { StoredConfigQuery } from '../lib/queries'
import { type Base, type Conflict, draftReducer, InitialDraftState, isDirty, savedOf } from './draft-state'

/**
 * The one draft of the stored document, above the routes, so every screen edits the same draft and a
 * promo and a placement change publish together (docs/admin.md, "The draft"). It is seeded from
 * `GET /api/config` with the version it was read at, kept in `sessionStorage` while it has changes,
 * checked as it is edited with the publish check the api runs, and published with that version as
 * `baseVersion`.
 */
export type DraftEditor = {
  /** The newest stored version as last read, with when, who and what is served. */
  stored: AdminStoredConfig | undefined
  /** Reading the stored document: pending until the first answer, or its error. */
  loading: boolean
  loadError: Error | null
  reload: () => void
  base: Base | null
  /** Changes whenever the whole draft is replaced (`DraftState.generation`). */
  generation: number
  draft: JsonObject
  changes: Change[]
  dirty: boolean
  /** What the publish check says of the draft, and of the last refused publish until the next edit. */
  problems: Problem[]
  edit: (edit: (draft: JsonObject) => JsonObject) => void
  replace: (draft: JsonObject) => void
  discard: () => void
  publish: (note: string) => Promise<WriteResult>
  publishing: boolean
  /** The message of the last failed publish, until the next one. */
  publishError: string | null
  rollback: (version: number, note: string) => Promise<WriteResult>
  rollingBack: boolean
  conflict: Conflict | null
  /**
   * Text typed in the JSON tab and not applied, with the draft it was begun from. Held here, above the
   * tabs and the screens, so moving away does not lose it.
   */
  jsonEdit: JsonEdit | null
  setJsonEdit: (edit: JsonEdit | null) => void
  /** Keeps the draft's changes over the newer version, with the items deleted underneath named in [keep] (`keptKey`). */
  keepMine: (keep?: string[]) => void
  takeTheirs: () => void
}

/** Unapplied text of the JSON tab, and the draft it was begun from. */
export type JsonEdit = { text: string; from: JsonObject }

/** What a publish or a rollback came to: the version written, or why not. */
export type WriteResult =
  | { ok: true; published: AdminPublished }
  | {
      ok: false
      message: string
      /** Another version landed first; the stored config is being read again. */ conflict: boolean
    }

const NotLoaded: WriteResult = { ok: false, message: 'The stored config has not been read yet.', conflict: false }

const DraftContext = createContext<DraftEditor | null>(null)

/** The draft, for a component under [DraftProvider]. */
export function useDraft(): DraftEditor {
  const editor = useContext(DraftContext)
  if (editor === null) throw new Error('useDraft is used outside a DraftProvider')
  return editor
}

const noteOf = (note: string): { note?: string } => (note.trim() === '' ? {} : { note: note.trim() })

const messageOf = (error: unknown): string =>
  error instanceof Error ? error.message : 'The request failed for a reason the dashboard does not know.'

const written = (published: AdminPublished): WriteResult => ({ ok: true, published })
const failed = (error: unknown): WriteResult => ({
  ok: false,
  message: messageOf(error),
  conflict: error instanceof ApiError && error.code === ApiErrorCode.Conflict,
})

export function DraftProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient()
  const stored = useQuery(StoredConfigQuery)
  const [state, dispatch] = useReducer(draftReducer, InitialDraftState)
  const [jsonEdit, setJsonEdit] = useState<JsonEdit | null>(null)

  useEffect(() => {
    if (stored.data !== undefined) dispatch({ type: 'loaded', stored: stored.data, saved: readSavedDraft() })
  }, [stored.data])

  useEffect(() => {
    if (state.base !== null) writeSavedDraft(savedOf(state))
  }, [state])

  const dirty = isDirty(state)
  const unsaved = dirty || jsonEdit !== null
  useEffect(() => {
    if (!unsaved) return
    // Leaving the page asks first. Moving between screens does not: they share the draft.
    const ask = (event: BeforeUnloadEvent) => event.preventDefault()
    window.addEventListener('beforeunload', ask)
    return () => window.removeEventListener('beforeunload', ask)
  }, [unsaved])

  const refresh = useCallback(() => queryClient.invalidateQueries({ queryKey: ['config'] }), [queryClient])

  const publishing = useMutation({
    mutationFn: ({ base, draft, note }: { base: Base; draft: JsonObject; note: string }) =>
      publishConfig({ config: publishBody(base.config, draft), baseVersion: base.version ?? 0, ...noteOf(note) }),
    onSuccess: (published) => {
      dispatch({ type: 'published', base: { config: published.config, version: published.version } })
      void refresh()
    },
    onError: (error) => {
      if (error instanceof ApiError && error.code === ApiErrorCode.BadRequest) {
        dispatch({ type: 'refused', problems: problemsFromMessage(error.message) })
      }
      if (error instanceof ApiError && error.code === ApiErrorCode.Conflict) void refresh()
    },
  })

  const rollingBack = useMutation({
    mutationFn: ({ base, version, note }: { base: Base; version: number; note: string }) =>
      rollbackConfig({ version, baseVersion: base.version ?? 0, ...noteOf(note) }),
    onSuccess: (published) => {
      dispatch({ type: 'rolled-back', base: { config: published.config, version: published.version } })
      void refresh()
    },
    onError: (error) => {
      if (error instanceof ApiError && error.code === ApiErrorCode.Conflict) void refresh()
    },
  })

  const { base, draft, conflict, refused } = state
  const changes = useMemo(() => (base === null ? [] : reviewChanges(base.config, draft)), [base, draft])
  const local = useMemo(
    () => [
      ...draftProblems(draft, stored.data?.experimentKeys.keys ?? []),
      ...idProblems(draft, base === null ? [] : promosOf(base.config)),
    ],
    [draft, base, stored.data],
  )
  const problems = useMemo(() => {
    const known = new Set(local.map((problem) => `${problem.path}\n${problem.message}`))
    return [...local, ...refused.filter((problem) => !known.has(`${problem.path}\n${problem.message}`))]
  }, [local, refused])

  const edit = useCallback((change: (draft: JsonObject) => JsonObject) => dispatch({ type: 'edit', edit: change }), [])
  const replace = useCallback((next: JsonObject) => dispatch({ type: 'replace', draft: next }), [])
  // Discard throws away what was typed in the JSON tab too: it is a change that was never applied.
  const discard = useCallback(() => {
    dispatch({ type: 'discard' })
    setJsonEdit(null)
  }, [])
  const resetPublish = publishing.reset
  const keepMine = useCallback(
    (keep: string[] = []) => {
      resetPublish()
      dispatch({ type: 'keep-mine', keep })
    },
    [resetPublish],
  )
  const takeTheirs = useCallback(() => {
    resetPublish()
    dispatch({ type: 'take-theirs' })
  }, [resetPublish])

  const editor: DraftEditor = {
    stored: stored.data,
    loading: stored.isPending,
    loadError: stored.error,
    reload: () => void stored.refetch(),
    base,
    generation: state.generation,
    draft,
    changes,
    dirty,
    problems,
    edit,
    replace,
    discard,
    publish: async (note) => {
      if (base === null) return NotLoaded
      return publishing.mutateAsync({ base, draft, note }).then(written, failed)
    },
    publishing: publishing.isPending,
    publishError: publishing.error === null ? null : messageOf(publishing.error),
    rollback: async (version, note) => {
      if (base === null) return NotLoaded
      return rollingBack.mutateAsync({ base, version, note }).then(written, failed)
    },
    rollingBack: rollingBack.isPending,
    conflict,
    keepMine,
    takeTheirs,
    jsonEdit,
    setJsonEdit,
  }

  return <DraftContext.Provider value={editor}>{children}</DraftContext.Provider>
}

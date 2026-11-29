import { z } from 'zod'
import type { JsonObject } from './json'

/**
 * The draft kept in `sessionStorage` while it has changes, so a reload of the tab keeps it: the draft,
 * and the document and version it was made from, which carrying it over a newer version needs.
 */
export type SavedDraft = { baseVersion: number | null; base: JsonObject; draft: JsonObject }

const Key = 'pocketvcr-admin-draft'

const Saved = z.object({
  baseVersion: z.number().int().nullable(),
  base: z.record(z.string(), z.unknown()),
  draft: z.record(z.string(), z.unknown()),
})

/**
 * The saved draft, or null when there is none or what is there does not read.
 */
export function readSavedDraft(storage: Storage | undefined = globalThis.sessionStorage): SavedDraft | null {
  try {
    const text = storage?.getItem(Key)
    if (text == null) return null
    const parsed = Saved.safeParse(JSON.parse(text))
    return parsed.success ? parsed.data : null
  } catch {
    return null
  }
}

/**
 * Keeps `saved`, or forgets the saved draft when `saved` is null. A storage that refuses is let be.
 */
export function writeSavedDraft(saved: SavedDraft | null, storage: Storage | undefined = globalThis.sessionStorage) {
  try {
    if (saved === null) storage?.removeItem(Key)
    else storage?.setItem(Key, JSON.stringify(saved))
  } catch {
    // A full or blocked storage loses only the copy kept for a reload.
  }
}

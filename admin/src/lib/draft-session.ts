import { z } from 'zod'
import type { JsonObject } from './json'

/**
 * Draft kept in `sessionStorage` while it has changes, so a tab reload keeps it. Holds
 * the draft, plus the document and version it was made from, which are needed to carry it
 * over a newer version.
 */
export type SavedDraft = { baseVersion: number | null; base: JsonObject; draft: JsonObject }

const Key = 'pocketvcr-admin-draft'

const Saved = z.object({
  baseVersion: z.number().int().nullable(),
  base: z.record(z.string(), z.unknown()),
  draft: z.record(z.string(), z.unknown()),
})

/**
 * Returns the saved draft, or null when there is none or the stored value does not parse.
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
 * Keeps `saved`, or forgets the saved draft when `saved` is null. Ignores a storage that refuses.
 */
export function writeSavedDraft(saved: SavedDraft | null, storage: Storage | undefined = globalThis.sessionStorage) {
  try {
    if (saved === null) storage?.removeItem(Key)
    else storage?.setItem(Key, JSON.stringify(saved))
  } catch {
    // A full or blocked storage loses only the copy kept for a reload.
  }
}

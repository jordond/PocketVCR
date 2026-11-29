import { RemoteConfigTable } from '@pocketvcr/shared'

/**
 * Writes `data` into `remote_config` as the newest row, whatever is newest now, with no audit row:
 * a history written by hand, for a test to start from. Gives the row's version. The api itself only
 * appends through `D1RemoteConfigHistoryRepo.appendIfNewest`, which writes the audit row with it.
 */
export async function seedVersion(
  db: D1Database,
  data: unknown,
  { actor, note, createdAt }: { actor: string | null; note: string | null; createdAt: number },
): Promise<number> {
  const row = await db
    .prepare(`INSERT INTO ${RemoteConfigTable} (data, actor, note, created_at) VALUES (?, ?, ?, ?) RETURNING version`)
    .bind(JSON.stringify(data), actor, note, createdAt)
    .first<{ version: number }>()
  if (row === null) throw new Error(`${RemoteConfigTable} gave no version for the new row`)
  return row.version
}

import { z } from 'zod'
import { ExperimentKeysEverMax } from './publish-targeting'

/**
 * The wire shapes of the api's `/v1/admin/*` routes, which only the dashboard calls (docs/admin.md).
 * They are not part of the contract: the app never sees them, and nothing in `contract/` describes
 * them.
 */

/** The headers the dashboard's Worker stamps on every call it proxies to the api. */
export const AdminHeader = {
  /** The internal secret. The api's `requireAdmin` admits a request only when it matches. */
  InternalSecret: 'X-Internal-Secret',
  /** Who is signed in to the dashboard. Recorded with every change, never used to decide access. */
  Actor: 'X-Admin-Actor',
} as const

/** The actor of an admin request that names none. */
export const UnknownAdminActor = 'admin:unknown'

/** The most rows a history or audit route lists at once, and how many it lists when not told. */
export const AdminListLimit = { max: 100, default: 20 } as const

/**
 * `?limit=&before=`. `limit` is a whole number from 1 to [AdminListLimit.max], [AdminListLimit.default]
 * when absent. `before`, for the next page, lists only the rows older than the one it names: a version
 * for the history, an id for the audit log.
 */
export const AdminListQuery = z.strictObject({
  limit: z.coerce.number().int().min(1).max(AdminListLimit.max).default(AdminListLimit.default),
  before: z.coerce.number().int().min(1).optional(),
})

/** A JSON object, as the config routes take and give a document: anything else is refused. */
const JsonObject = z.record(z.string(), z.unknown())

/** `GET /v1/admin/config`: the newest row of the history, the stored document as written. */
export const AdminStoredConfig = z.object({
  /** The stored document, `{}` while nothing is published. Not the served one: nothing is stripped. */
  config: JsonObject,
  /** The version, null while nothing is published. */
  version: z.number().int().nullable(),
  /** When it was published, in epoch milliseconds. */
  publishedAt: z.number().nullable(),
  actor: z.string().nullable(),
  note: z.string().nullable(),
  /**
   * The version KV holds, which is what the app is served, and when it was published. Null while KV
   * holds none. It is behind `version` when a KV write failed after its row was appended.
   */
  served: z.object({ version: z.number().int(), publishedAt: z.number() }).nullable(),
  /**
   * The distinct experiment keys of every version published, and the cap on them
   * (`ExperimentKeysEverMax`), for the dashboard to count and to run the publish check with. Absent
   * from an api before the cap: no keys.
   */
  experimentKeys: z
    .object({ keys: z.array(z.string()), cap: z.number().int() })
    .default({ keys: [], cap: ExperimentKeysEverMax }),
})
export type AdminStoredConfig = z.infer<typeof AdminStoredConfig>

/** One row of `GET /v1/admin/config/history`, newest first, as `kit config history` lists it. */
export const AdminConfigVersion = z.object({
  version: z.number().int(),
  publishedAt: z.number(),
  actor: z.string().nullable(),
  note: z.string().nullable(),
})
export type AdminConfigVersion = z.infer<typeof AdminConfigVersion>

export const AdminConfigHistory = z.object({ versions: z.array(AdminConfigVersion) })
export type AdminConfigHistory = z.infer<typeof AdminConfigHistory>

/**
 * `GET /v1/admin/config/versions/:version`: one version of the history with its document as written,
 * for the dashboard's diff of a version against the one before.
 */
export const AdminConfigVersionDocument = AdminConfigVersion.extend({ config: JsonObject })
export type AdminConfigVersionDocument = z.infer<typeof AdminConfigVersionDocument>

/** The `:version` of `GET /v1/admin/config/versions/:version`: a whole number from 1. */
export const AdminVersionParam = z.strictObject({ version: z.coerce.number().int().min(1) })

/** A note kept with a version: trimmed, at most 500 characters. */
const Note = z.string().trim().min(1).max(500)

/**
 * The newest version a change was made against: `null` or `0` for nothing published. With it, a
 * change is written only while that version is still the newest, and is otherwise refused with a
 * `409 CONFLICT`, so an edit made over a version someone has since replaced is not applied over theirs.
 */
const BaseVersion = z.number().int().min(0).nullable()

/** `PUT /v1/admin/config`: a partial document, merged over the newest version and checked whole. */
export const AdminPublishBody = z.strictObject({
  config: JsonObject,
  note: Note.optional(),
  baseVersion: BaseVersion.optional(),
})
export type AdminPublishBody = z.infer<typeof AdminPublishBody>

/** `POST /v1/admin/config/rollback`: the version to publish again. */
export const AdminRollbackBody = z.strictObject({
  version: z.number().int().min(1),
  note: Note.optional(),
  baseVersion: BaseVersion.optional(),
})
export type AdminRollbackBody = z.infer<typeof AdminRollbackBody>

/**
 * What a publish or a rollback wrote, and what the check warned of, which did not stop it: two
 * experiments that may share installs and change the same thing. Absent from an api before targeting.
 */
export const AdminPublished = z.object({
  version: z.number().int(),
  publishedAt: z.number(),
  config: JsonObject,
  warnings: z.array(z.object({ path: z.array(z.union([z.string(), z.number()])), message: z.string() })).default([]),
})
export type AdminPublished = z.infer<typeof AdminPublished>

/** The kinds of change the audit log records. */
export const AdminAuditEvent = { ConfigPublish: 'config.publish', ConfigRollback: 'config.rollback' } as const
export type AdminAuditEvent = (typeof AdminAuditEvent)[keyof typeof AdminAuditEvent]

/** The D1 table of the audit log, append-only (`api/migrations/0002_admin_audit.sql`). */
export const AdminAuditTable = 'admin_audit'

/** One row of `GET /v1/admin/audit`, newest first. */
export const AdminAuditEntry = z.object({
  id: z.number().int(),
  at: z.number(),
  actor: z.string(),
  eventType: z.string(),
  subjectId: z.string(),
  data: z.unknown(),
})
export type AdminAuditEntry = z.infer<typeof AdminAuditEntry>

export const AdminAuditList = z.object({ entries: z.array(AdminAuditEntry) })
export type AdminAuditList = z.infer<typeof AdminAuditList>

/** `GET /api/me` on the dashboard's own Worker: who is signed in. */
export const AdminMe = z.object({ actor: z.string() })
export type AdminMe = z.infer<typeof AdminMe>

/** The body of every error the api answers with. */
export const AdminErrorBody = z.object({ error: z.object({ code: z.string(), message: z.string() }) })
export type AdminErrorBody = z.infer<typeof AdminErrorBody>

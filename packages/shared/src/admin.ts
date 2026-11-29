import { z } from 'zod'
import { ExperimentKeysEverMax } from './publish-targeting'

/*
 * Defines the wire shapes for the api's `/v1/admin/*` routes. Only the dashboard calls them. They
 * are outside the contract: the app never sees them, and nothing in `contract/` describes them.
 */

/**
 * Headers the dashboard's Worker adds to every call it proxies to the api.
 */
export const AdminHeader = {
  /**
   * Carries the internal secret. The api's `requireAdmin` admits a request only when it matches.
   */
  InternalSecret: 'X-Internal-Secret',
  /**
   * Names the operator signed in to the dashboard. Recorded with every change, never
   * used to decide access.
   */
  Actor: 'X-Admin-Actor',
} as const

export const UnknownAdminActor = 'admin:unknown'

/**
 * Maximum and default row counts for one page of a history or audit listing.
 */
export const AdminListLimit = { max: 100, default: 20 } as const

/**
 * Query: `?limit=&before=`. `limit` is a whole number from 1 to `AdminListLimit.max`, and defaults
 * to `AdminListLimit.default`. `before` requests the next page: it lists only rows older than the
 * one it names (a version for the history, an id for the audit log).
 */
export const AdminListQuery = z.strictObject({
  limit: z.coerce.number().int().min(1).max(AdminListLimit.max).default(AdminListLimit.default),
  before: z.coerce.number().int().min(1).optional(),
})

const JsonObject = z.record(z.string(), z.unknown())

/**
 * `GET /v1/admin/config`: returns the newest history row, with the stored document as written.
 */
export const AdminStoredConfig = z.object({
  /**
   * Stored document, `{}` while nothing is published. Nothing is stripped, unlike
   * the served document.
   */
  config: JsonObject,
  /**
   * Version number, null while nothing is published.
   */
  version: z.number().int().nullable(),
  /**
   * Publish time, in epoch milliseconds.
   */
  publishedAt: z.number().nullable(),
  actor: z.string().nullable(),
  note: z.string().nullable(),
  /**
   * Version held in KV (the one the app is served) and its publish time. Null while KV holds none.
   * Lags behind `version` when a KV write failed after its row was appended.
   */
  served: z.object({ version: z.number().int(), publishedAt: z.number() }).nullable(),
  /**
   * Lists the distinct experiment keys across every published version, with their cap
   * (`ExperimentKeysEverMax`). The dashboard counts them and runs the publish check with them. An
   * api from before the cap omits this field, which means no keys.
   */
  experimentKeys: z
    .object({ keys: z.array(z.string()), cap: z.number().int() })
    .default({ keys: [], cap: ExperimentKeysEverMax }),
})
export type AdminStoredConfig = z.infer<typeof AdminStoredConfig>

/**
 * One row of `GET /v1/admin/config/history`, newest first, as `kit config history` lists it.
 */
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
 * `GET /v1/admin/config/versions/:version`: returns one version from the history with its document
 * as written. The dashboard uses it to diff a version against the previous one.
 */
export const AdminConfigVersionDocument = AdminConfigVersion.extend({ config: JsonObject })
export type AdminConfigVersionDocument = z.infer<typeof AdminConfigVersionDocument>

export const AdminVersionParam = z.strictObject({ version: z.coerce.number().int().min(1) })

/**
 * Maximum length of a version's note in characters, after trimming. A publish or rollback with a
 * longer note is refused, and the dashboard's note field stops at this length.
 */
export const NoteMax = 500

const Note = z.string().trim().min(1).max(NoteMax)

/**
 * Names the newest version the change was made against (`null` or `0` when nothing is published).
 * The change is written only while that version is still the newest. Otherwise it is refused with
 * `409 CONFLICT`, so an edit never overwrites a version someone else published in the meantime.
 */
const BaseVersion = z.number().int().min(0).nullable()

/**
 * `PUT /v1/admin/config`: takes a partial document, merges it over the newest version and
 * checks the result whole.
 */
export const AdminPublishBody = z.strictObject({
  config: JsonObject,
  note: Note.optional(),
  baseVersion: BaseVersion.optional(),
})
export type AdminPublishBody = z.infer<typeof AdminPublishBody>

/**
 * `POST /v1/admin/config/rollback`: names the version to publish again.
 */
export const AdminRollbackBody = z.strictObject({
  version: z.number().int().min(1),
  note: Note.optional(),
  baseVersion: BaseVersion.optional(),
})
export type AdminRollbackBody = z.infer<typeof AdminRollbackBody>

/**
 * Describes one problem or warning in a document. The path lists the keys and list indexes down to
 * the field (`['store', 'promos', 0, 'target']`), and the message uses the publish check's wording.
 */
export const AdminProblem = z.object({ path: z.array(z.union([z.string(), z.number()])), message: z.string() })
export type AdminProblem = z.infer<typeof AdminProblem>

/**
 * Reports what a publish or rollback wrote, with any warnings from the check. A warning does not
 * stop the write: for example, two experiments that may share installs and change the same thing.
 * An api from before targeting omits the warnings.
 */
export const AdminPublished = z.object({
  version: z.number().int(),
  publishedAt: z.number(),
  config: JsonObject,
  warnings: z.array(AdminProblem).default([]),
})
export type AdminPublished = z.infer<typeof AdminPublished>

export const AdminAuditEvent = { ConfigPublish: 'config.publish', ConfigRollback: 'config.rollback' } as const
export type AdminAuditEvent = (typeof AdminAuditEvent)[keyof typeof AdminAuditEvent]

/**
 * One row of `GET /v1/admin/audit`, newest first.
 */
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

/**
 * `GET /api/me` on the dashboard's own Worker: returns the signed-in operator.
 */
export const AdminMe = z.object({ actor: z.string() })
export type AdminMe = z.infer<typeof AdminMe>

/**
 * Body of every error the api returns. `code` is one of `ErrorCode`, typed as any text so a code
 * added by a later api still parses. `problems` comes with the `400` when the check refuses a
 * publish or rollback. It repeats `message` as separate problems so a form can show each at its
 * field. Empty on any other error, and on an api from before the field existed.
 */
export const AdminErrorBody = z.object({
  error: z.object({ code: z.string(), message: z.string(), problems: z.array(AdminProblem).default([]) }),
})
export type AdminErrorBody = z.infer<typeof AdminErrorBody>

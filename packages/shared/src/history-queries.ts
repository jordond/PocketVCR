/**
 * D1 table that holds every published document. Append-only
 * (`api/migrations/0001_remote_config.sql`).
 */
export const RemoteConfigTable = 'remote_config'

/**
 * `FROM` clause for a query over every entry of `experiments` in every version of
 * `RemoteConfigTable`. `r` is the row and `e` the entry (`json_each`). A row that is not JSON, or
 * whose `experiments` is absent or not a list, yields no entries. An entry can be of any type, and
 * SQLite may evaluate the terms of a `WHERE` in any order, so a query reads an entry's fields only
 * under `CASE WHEN e.type = 'object'`.
 */
export const ExperimentEntriesFrom =
  `${RemoteConfigTable} AS r, ` +
  `json_each(CASE WHEN json_valid(r.data) AND json_type(r.data, '$.experiments') = 'array' ` +
  `THEN json_extract(r.data, '$.experiments') ELSE '[]' END) AS e`

/**
 * Selects the distinct experiment keys across every version in `RemoteConfigTable`. The api and
 * `kit config` both run this one query to enforce the cap on keys ever published
 * (`ExperimentKeysEverMax`). An entry counts when it is an object with a text `key` and an `arms`
 * list: a stored experiment. An entry in the old served shape (`key` and `variant`, no `arms`) is
 * an assignment the server never put an install in, so it does not count. A row that is not JSON,
 * or whose `experiments` is absent, empty or not a list, yields nothing.
 */
export const ExperimentKeysQuery =
  `SELECT DISTINCT json_extract(e.value, '$.key') AS key FROM ${ExperimentEntriesFrom} ` +
  `WHERE e.type = 'object' AND (CASE WHEN e.type = 'object' THEN json_type(e.value, '$.arms') END) = 'array' ` +
  `AND (CASE WHEN e.type = 'object' THEN json_type(e.value, '$.key') END) = 'text' ORDER BY key`

/**
 * D1 table that holds the audit log. Append-only (`api/migrations/0002_admin_audit.sql`).
 */
export const AdminAuditTable = 'admin_audit'

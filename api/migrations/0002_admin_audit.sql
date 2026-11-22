-- Every change an operator made, newest last (docs/api.md, "The audit log"). Append-only: one row per
-- publish (`config.publish`) or rollback (`config.rollback`), written in the same D1 batch as the
-- version it records, so neither lands without the other. Nothing updates or deletes a row.
--
-- `id` is the order and the cursor: AUTOINCREMENT, so an id is never reused. `at` is when, in epoch
-- milliseconds; the writers set it, and the default is only for a row written by hand. `actor` is who
-- (the operator's email from the dashboard, `cli:<username>` from `kit config`). `event_type` is what,
-- `subject_id` what it was made against (`remote_config` for the store display config), and `data`
-- a JSON object of the details: for a config event, the version it wrote and its note.
CREATE TABLE admin_audit (
  id INTEGER PRIMARY KEY AUTOINCREMENT,
  at INTEGER NOT NULL DEFAULT (CAST(strftime('%s', 'now') AS INTEGER) * 1000),
  actor TEXT NOT NULL,
  event_type TEXT NOT NULL,
  subject_id TEXT NOT NULL,
  data TEXT NOT NULL
);

CREATE INDEX admin_audit_at ON admin_audit (at);

CREATE TRIGGER admin_audit_no_update BEFORE UPDATE ON admin_audit
BEGIN
  SELECT RAISE(ABORT, 'admin_audit is append-only');
END;

CREATE TRIGGER admin_audit_no_delete BEFORE DELETE ON admin_audit
BEGIN
  SELECT RAISE(ABORT, 'admin_audit is append-only');
END;

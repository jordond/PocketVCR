-- Records every change an operator made, newest last. Append-only: each publish (`config.publish`)
-- or rollback (`config.rollback`) adds one row, written in the same D1 batch as the version it
-- records, so neither lands without the other. Nothing updates or deletes a row.
--
-- `id` sets the order and serves as the cursor. It is AUTOINCREMENT, so an id is never reused. `at`
-- is the time in epoch milliseconds. The writers set it, and the default applies only to a row
-- written by hand. `actor` names the operator (their email from the dashboard, `cli:<username>`
-- from `kit config`). `event_type` names the change, `subject_id` names its target (`remote_config`
-- for the store display config), and `data` holds the details as a JSON object. For a config event,
-- that is the version it wrote and its note.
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

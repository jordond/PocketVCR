-- Every store display config ever published, newest last (docs/api.md, "Publishing"). Append-only:
-- a publish and a rollback each add a row, and nothing updates or deletes one. KV `CONFIG` holds a
-- copy of the newest, which is what the Worker serves.
--
-- `data` is the stored document as JSON, checked whole before it was written. `actor` is who wrote
-- it (`cli:<username>`), `note` why. `created_at` is in epoch milliseconds; the writers set it, and
-- the default is only for a row written by hand.
CREATE TABLE remote_config (
  version INTEGER PRIMARY KEY AUTOINCREMENT,
  data TEXT NOT NULL,
  actor TEXT,
  note TEXT,
  created_at INTEGER NOT NULL DEFAULT (CAST(strftime('%s', 'now') AS INTEGER) * 1000)
);

CREATE TRIGGER remote_config_no_update BEFORE UPDATE ON remote_config
BEGIN
  SELECT RAISE(ABORT, 'remote_config is append-only');
END;

CREATE TRIGGER remote_config_no_delete BEFORE DELETE ON remote_config
BEGIN
  SELECT RAISE(ABORT, 'remote_config is append-only');
END;

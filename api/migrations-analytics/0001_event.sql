-- Stores the usage counts the app sends to `POST /v1/events`, one row per event. It has its own
-- database, `pocketvcr-analytics`, because a long write holds a whole D1 database and the config
-- and its history must never wait behind this.
--
-- Not append-only, unlike `remote_config` and `admin_audit`. Turning the app's switch off erases an
-- analytics ID's rows (`DELETE /v1/events`), and a daily cron prunes rows older than 25 months.
--
-- `id` is the event's own UUID, made on the device, so a batch sent twice is stored once (`INSERT
-- OR IGNORE`). `install` is the analytics ID. It is random and used for nothing else, and is
-- never the config's install id or the Support ID. `ts` is the device's clock and `received_at`
-- the server's, both in epoch milliseconds. The dashboard buckets on `ts`, which the route keeps
-- within 8 days of `received_at`. The two purchase events have both times coarsened to the hour.
-- `props` holds the event's properties as JSON: enums, flags, buckets and small counts only. No
-- IP address is stored.
--
-- WITHOUT ROWID makes the primary key the table, so an insert writes the row and its three indexes.
CREATE TABLE event (
  id TEXT PRIMARY KEY,
  name TEXT NOT NULL,
  install TEXT NOT NULL,
  session TEXT NOT NULL,
  ts INTEGER NOT NULL,
  received_at INTEGER NOT NULL,
  platform TEXT NOT NULL,
  version TEXT NOT NULL,
  build TEXT NOT NULL,
  os TEXT NOT NULL,
  model TEXT NOT NULL,
  language TEXT NOT NULL,
  form TEXT NOT NULL,
  standing TEXT NOT NULL,
  -- 1 marks a development build. The dashboard leaves those rows out.
  debug INTEGER NOT NULL DEFAULT 0,
  props TEXT NOT NULL
) WITHOUT ROWID;

CREATE INDEX event_name_ts ON event (name, ts);
CREATE INDEX event_install_ts ON event (install, ts);
CREATE INDEX event_ts ON event (ts);

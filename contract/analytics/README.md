# contract/analytics

The usage counts the app sends to `POST /v1/events` (docs/api.md, "Usage counts").

- `events.json`: one batch holding every event the app can send, each with every property it can
  carry. The app's `AnalyticsContractTest` writes each event and must get exactly these, and the shared
  package and the Worker must store every one. `events.json` reads at the time of its first event.
- `dropped.json`: a batch of awkward events, with `dropped.expected.json`: the time it is read at,
  the ids that are stored and how many are dropped. The rest of the batch is kept.
- `skewed.json`: a batch from a phone whose clock is three days fast, with `skewed.expected.json`: the
  time each event is stored with once the clock's error, measured from the batch's `sent`, is taken
  off, and the one that is then too old.
- `not-a-batch.json`: a body the route refuses whole, with a `400`.

A new event or property is added to the zod schema in `packages/shared/src/analytics-events.ts`, to the
app's `AnalyticsEvent`, and here.

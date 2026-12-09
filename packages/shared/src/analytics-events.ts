import { z } from 'zod'
import { ExperimentKeyMax, ExperimentKeyPattern, ExperimentsMax, VariantMax } from './publish-targeting'
import { Placements } from './remote-config'
import { parseTarget } from './store-target'

/*
 * Defines the usage counts the app sends to `POST /v1/events`. The vocabulary is closed: every
 * event is named here with the properties it may carry, and each property is an enum, a flag, a
 * bucket or a small count. Nothing the user typed and nothing about a video's content is allowed.
 * The app sends these over the wire, so they are part of the contract: `contract/analytics/` holds
 * what the app writes, and the app's `AnalyticsContractTest` and this package read the same files.
 */

/**
 * Header and value the events route sets on every response. A proxy's response has neither.
 */
export const EventsHeader = 'X-PVCR-Events'
export const EventsStored = 'stored'

const Day = 24 * 60 * 60 * 1000

export const EventLimits = {
  batchEvents: 50,
  /**
   * Maximum body size, in bytes. Fifty of the largest events come to about 17 KB, so this leaves
   * room. The app drops a batch whole when it is refused for size.
   */
  batchBytes: 64 * 1024,
  /**
   * Maximum time an event's device time may trail the server's clock. The app's queue keeps 7 days.
   */
  maxAgeMs: 8 * Day,
  /**
   * Maximum time an event's device time may lead the server's clock. Allows for a
   * clock set a little fast.
   */
  maxAheadMs: 10 * 60 * 1000,
  /**
   * Threshold for clock correction. When a device's clock differs from the server's by more than
   * this, its events' times are shifted by the difference, measured from the batch's `sent`.
   */
  clockSkewMs: 5 * 60 * 1000,
  /**
   * Maximum events stored for one analytics ID in 24 hours.
   */
  perInstallPerDay: 2000,
  /**
   * Retention for a raw event: 25 months, as the privacy policy says.
   */
  retentionMs: 761 * Day,
} as const

/**
 * Count of videos or tapes.
 */
export const CountBuckets = ['0', '1', '2-3', '4-6', '7+'] as const
/**
 * Duration: a tape's length, time watched, or how long a copy took.
 */
export const DurationBuckets = ['<30s', '<2m', '<10m', '<30m', '30m+'] as const
/**
 * Whole days since the app was first opened.
 */
export const DaysBuckets = ['0', '1', '2-6', '7-29', '30+'] as const

/**
 * Screens a `screen_view` can name. Mirrors the app's routes.
 */
export const Screens = [
  'intro',
  'shelf',
  'video_grid',
  'label_maker',
  'tape_contents',
  'trim',
  'player',
  'export',
  'store',
  'card',
  'category',
  'pack',
  'own_store',
  'joined',
  'settings',
  'deck',
  'app_icon',
  'licences',
] as const

/**
 * Places where a guest hits a limit. Mirrors the app's `Gate`, and keeps `shelf` for builds from before the shelf
 * limit was removed.
 */
export const Gates = ['shelf', 'quality', 'watermark', 'icons', 'text', 'members_pack'] as const

export const StoreDoors = [
  'settings',
  'shelf_count',
  'foot_button',
  'flyer',
  'done_offer',
  'snackbar',
  'chooser',
] as const

/**
 * Kinds of failure for a tape or a copy. Mirrors the app's `MediaError` by kind.
 * Sentry keeps the detail.
 */
/**
 * Lists the tape formats a copy can be made in, so a copy's leader can be read per format.
 */
export const TapeFormats = ['vhs', 'betamax', 'hi8', 'cctv', 'broadcast'] as const

export const FailureKinds = ['unreadable', 'unsupported', 'no_space', 'interrupted', 'busy', 'unknown'] as const

/**
 * Reasons a purchase failed. Mirrors the app's `BillingFailure`.
 */
export const PurchaseFailureKinds = ['unavailable', 'not_allowed', 'network', 'store'] as const

/**
 * Settings a `setting_changed` can name.
 */
export const SettingKeys = [
  'auto_play',
  'auto_rewind',
  'sounds',
  'vibration',
  'default_speed',
  'default_wear',
  'tv_glass',
  'osd',
  'date_stamp',
  'zoom',
] as const

/**
 * Matches an enum value as the app writes it: a short lowercase token, never free text.
 */
const Token = z
  .string()
  .regex(/^[a-z0-9]+(?:_[a-z0-9]+)*$/)
  .max(24)
const Count = z.enum(CountBuckets)
const Duration = z.enum(DurationBuckets)
const Quality = z.enum(['480', '720', '1080', '2160'])
/**
 * Small whole number, such as how many times a key was pressed in one sitting.
 */
const Presses = z.number().int().min(0).max(999)
/**
 * Store item, written in a promo target's grammar: `card`, `bundle:decks`, `pack:RecRoom`.
 */
const Item = z.string().refine((text) => {
  const target = parseTarget(text)
  return target !== null && target.type !== 'store' && target.type !== 'category'
}, 'not something the store sells')
const Placement = z.enum(Placements)
/**
 * Promo id, as the operator wrote it. Not checked against the config, because a
 * promo can be retired.
 */
const PromoId = z
  .string()
  .min(1)
  .max(64)
  .regex(/^[A-Za-z0-9][A-Za-z0-9_.:-]*$/)
/**
 * Maps each experiment this install is in to its arm.
 */
const Arms = z
  .record(z.string().regex(ExperimentKeyPattern).max(ExperimentKeyMax), z.string().min(1).max(VariantMax))
  .refine((arms) => Object.keys(arms).length <= ExperimentsMax, 'too many experiments')

const none = z.strictObject({})

/**
 * Lists every event by name, with its properties. An event is dropped when it carries a property
 * this release does not list or a value outside its enum. The schema is strict on purpose, so no
 * extra data gets through.
 */
export const EventProps = {
  // Funnel: does a new install reach a tape, a copy, a purchase.
  app_opened: z.strictObject({
    start: z.enum(['cold', 'warm']),
    days: z.enum(DaysBuckets),
    arms: Arms,
    tapes: Count,
  }),
  screen_view: z.strictObject({ screen: z.enum(Screens) }),
  intro_finished: z.strictObject({
    outcome: z.enum(['completed', 'skipped']),
    card: z.number().int().min(0).max(20),
    replay: z.boolean(),
  }),
  media_access_answered: z.strictObject({ answer: z.enum(['full', 'limited', 'denied']) }),
  videos_picked: z.strictObject({
    source: z.enum(['picker', 'grid', 'add_to_tape']),
    count: Count,
    duration: Duration,
    portrait: z.boolean(),
  }),
  tape_created: z.strictObject({ videos: Count }),
  tape_played: z.strictObject({ first: z.boolean(), videos: Count }),
  deck_session: z.strictObject({
    watched: Duration,
    ended: z.boolean(),
    rewinds: Presses,
    fast_forwards: Presses,
    searches: Presses,
    pauses: Presses,
    fullscreen: z.boolean(),
    remote: z.boolean(),
  }),
  export_started: z.strictObject({
    quality: Quality,
    text: z.boolean(),
    watermark: z.boolean(),
    leader: z.boolean().optional(),
    own_text: z.boolean().optional(),
    format: z.enum(TapeFormats).optional(),
    hiss: z.boolean().optional(),
  }),
  export_finished: z.strictObject({
    outcome: z.enum(['done', 'failed', 'cancelled']),
    quality: Quality,
    text: z.boolean(),
    watermark: z.boolean(),
    videos: Count,
    duration: Duration,
    elapsed: Duration,
    background: z.boolean(),
    leader: z.boolean().optional(),
    own_text: z.boolean().optional(),
    format: z.enum(TapeFormats).optional(),
    hiss: z.boolean().optional(),
    error: z.enum(FailureKinds).optional(),
  }),
  copy_saved: none,
  copy_shared: none,
  copy_storied: none,
  gate_shown: z.strictObject({ gate: z.enum(Gates), screen: z.enum(Screens) }),
  gate_closed: z.strictObject({ gate: z.enum(Gates), outcome: z.enum(['bought', 'not_now', 'dismissed']) }),
  store_opened: z.strictObject({ door: z.enum(StoreDoors) }),
  promo_shown: z.strictObject({ promo: PromoId, placement: Placement }),
  promo_tapped: z.strictObject({ promo: PromoId, placement: Placement }),
  promo_put_away: z.strictObject({ promo: PromoId, placement: Placement }),
  store_item_viewed: z.strictObject({ item: Item }),
  purchase_started: z.strictObject({ item: Item, from: z.enum(['gate', 'card_page', 'pack_page', 'own']) }),
  purchase_finished: z.strictObject({
    item: Item,
    outcome: z.enum(['bought', 'cancelled', 'failed', 'on_hold']),
    failure: z.enum(PurchaseFailureKinds).optional(),
  }),
  restore_finished: z.strictObject({
    outcome: z.enum(['restored', 'nothing', 'failed']),
    failure: z.enum(PurchaseFailureKinds).optional(),
  }),
  playback_failed: z.strictObject({ error: z.enum(FailureKinds) }),

  // Feature usage.
  look_saved: z.strictObject({
    tracking: z.boolean(),
    wear: z.boolean(),
    speed: z.boolean(),
    shape: z.boolean(),
    glass: z.boolean(),
    hiss: z.boolean().optional(),
    format: z.boolean(),
    reset: z.boolean(),
  }),
  label_saved: z.strictObject({
    title: z.boolean(),
    sleeve: z.boolean(),
    artwork: z.boolean(),
    date: z.boolean(),
  }),
  trim_saved: z.strictObject({ start: z.boolean(), end: z.boolean() }),
  tape_edited: z.strictObject({
    action: z.enum(['videos_added', 'videos_removed', 'videos_reordered', 'tape_deleted']),
  }),
  shelf_changed: z.strictObject({
    view: z.enum(['sleeves', 'shelf', 'grid']).optional(),
    order: z.enum(['recently_played', 'date_shot', 'name']).optional(),
  }),
  setting_changed: z.strictObject({ key: z.enum(SettingKeys), value: Token }),
  deck_style_changed: z.strictObject({ value: Token, owned: z.boolean() }),
  sound_set_changed: z.strictObject({ value: Token, owned: z.boolean() }),
  app_icon_changed: z.strictObject({ value: Token, owned: z.boolean() }),
  shelf_cleared: z.strictObject({ tapes: Count }),
  prices_failed: none,

  // Everything else.
  review_prompt_requested: none,
  rate_app_tapped: none,
  intro_replayed: none,
  legal_opened: z.strictObject({ page: z.enum(['privacy', 'terms']) }),
  support_id_copied: none,
  deletion_request_started: none,
  crash_reports_changed: z.strictObject({ on: z.boolean() }),
  licences_opened: none,
} as const satisfies Record<string, z.ZodType>

export type EventName = keyof typeof EventProps
export const EventNames = Object.keys(EventProps) as EventName[]

/**
 * Names the two events whose stored time is rounded to the hour.
 */
export const CoarseTimeEvents: readonly EventName[] = ['purchase_started', 'purchase_finished']

const Uuid = z.string().regex(/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/)

export const Standings = ['guest', 'member', 'owner'] as const
export const EventPlatforms = ['android', 'ios'] as const
export const FormFactors = ['phone', 'tablet', 'foldable'] as const

const EventFields = z.strictObject({
  /**
   * Event id, made on the device. A batch sent twice is stored once.
   */
  id: Uuid,
  name: z.string(),
  /**
   * Session id. A session is a run of events with no gap longer than 30 minutes.
   */
  session: Uuid,
  /**
   * Device clock time when the event was recorded, in epoch milliseconds.
   */
  ts: z.number().int().positive(),
  standing: z.enum(Standings),
  props: z.record(z.string(), z.unknown()),
})

/**
 * Describes a batch: the facts true of the device for the whole batch, and its events. The events
 * are `unknown` here and judged one by one (`readEventBatch`), so one event from a newer app does
 * not refuse the rest. A key this release does not know is ignored, for the same reason.
 */
export const EventBatch = z.object({
  /**
   * Analytics ID. Random, used for nothing else, and deleted when the switch goes off.
   */
  install: Uuid,
  platform: z.enum(EventPlatforms),
  /**
   * App version name, such as `1.2.0`.
   */
  version: z.string().regex(/^\d{1,4}(?:\.\d{1,4}){1,3}$/),
  /**
   * Build number, as the store counts builds.
   */
  build: z.string().regex(/^\d{1,9}$/),
  /**
   * Major version of the operating system.
   */
  os: z.string().regex(/^\d{1,3}$/),
  /**
   * Device model as the platform names it, such as `SM-F966B` or `iPhone17,2`.
   */
  model: z.string().regex(/^[A-Za-z0-9][A-Za-z0-9 ,._()+/-]{0,39}$/),
  /**
   * Language without a region, such as `en`.
   */
  language: z.string().regex(/^[a-z]{2,3}$/),
  form: z.enum(FormFactors),
  /**
   * True for a development build. The dashboard leaves these out.
   */
  debug: z.boolean().default(false),
  /**
   * Device clock time when the batch was sent, in epoch milliseconds. The difference from the
   * server's clock measures the device's clock error, so its events' times can be corrected. A
   * batch from an app before this field omits it, and its times are taken as they are.
   */
  sent: z.number().int().positive().optional(),
  events: z.array(z.unknown()).min(1).max(EventLimits.batchEvents),
})
export type EventBatch = z.infer<typeof EventBatch>

/**
 * `DELETE /v1/events`: names the analytics ID whose rows are erased.
 */
export const EventErasure = z.object({ install: Uuid })
export type EventErasure = z.infer<typeof EventErasure>

/**
 * Holds one event that was read. Its name is one of `EventNames` and its
 * properties are that event's.
 */
export type ReadEvent = {
  id: string
  name: EventName
  session: string
  ts: number
  standing: (typeof Standings)[number]
  props: Record<string, unknown>
}

const isEventName = (name: string): name is EventName => Object.hasOwn(EventProps, name)

/**
 * Reads one event of a batch. Returns null to drop it when it is not shaped like an event, has a
 * name or property this release does not know, has a value that does not parse, or has a device
 * time more than `EventLimits.maxAgeMs` behind or `EventLimits.maxAheadMs` ahead of `now`.
 */
export function readEvent(raw: unknown, now: number): ReadEvent | null {
  const fields = EventFields.safeParse(raw)
  if (!fields.success) return null
  const { id, name, session, ts, standing } = fields.data
  if (!isEventName(name)) return null
  if (ts > now + EventLimits.maxAheadMs || ts < now - EventLimits.maxAgeMs) return null
  const props = EventProps[name].safeParse(fields.data.props)
  if (!props.success) return null
  return { id, name, session, ts, standing, props: props.data as Record<string, unknown> }
}

export type ReadBatch = { batch: Omit<EventBatch, 'events' | 'sent'>; events: ReadEvent[]; dropped: number }

/**
 * Returns `raw` with its device time moved by `shift`, when it has a device time.
 */
function shifted(raw: unknown, shift: number): unknown {
  if (shift === 0 || typeof raw !== 'object' || raw === null || !('ts' in raw) || typeof raw.ts !== 'number') return raw
  return { ...raw, ts: Math.round(raw.ts + shift) }
}

/**
 * Reads a batch and judges each event on its own. Returns null when the body is not a batch at all.
 * An event id that appears twice is kept once.
 */
export function readEventBatch(body: unknown, now: number): ReadBatch | null {
  const parsed = EventBatch.safeParse(body)
  if (!parsed.success) return null
  const { events: raw, sent, ...batch } = parsed.data
  // A phone's clock can be days out. `sent` was read from the same clock as each event's time, a
  // moment before the batch arrived, so the difference from the server's clock is the clock's error.
  const skew = sent === undefined ? 0 : now - sent
  const shift = Math.abs(skew) > EventLimits.clockSkewMs ? skew : 0
  const seen = new Set<string>()
  const events: ReadEvent[] = []
  for (const candidate of raw) {
    const read = readEvent(shifted(candidate, shift), now)
    if (read === null || seen.has(read.id)) continue
    seen.add(read.id)
    events.push(read)
  }
  return { batch, events, dropped: raw.length - events.length }
}

import { z } from 'zod'
import { instant } from './instant'
import { isObject, nullAsAbsent, orAbsent, skipping, skippingRecord } from './lenient'

/*
 * The store display config as the app reads it (`RemoteConfig` in the app's
 * `core/model/config/`): the served document, with no server-only section. The fixtures in
 * `contract/remote-config/` hold the two readers to the same outcomes (docs/api.md, "The contract").
 *
 * As lenient as the app's reader, so a document written for a later release reads here as it does
 * on an older app:
 * - an unknown key is dropped, at every level
 * - an id (placement, target, tag, audience, featured) stays a string, never a closed enum. What
 *   this release can name is in `Placements`, `PromoTags`, `Audiences` and `parseTarget`, for
 *   checking at publish
 * - a null where a field has a default reads as the default, and a null optional field as absent
 * - a promo, placement, featured target or assignment that does not parse (no id, a field of the
 *   wrong type) is skipped, and the rest of the document stands
 * - a section of the wrong type (`schema`, `store` or one of its lists) reads as its default
 * - only a document that is not a JSON object at all cannot be read (`parseRemoteConfig` is null).
 *
 * A new field is optional with a default here and in the app, and gets a fixture.
 */

/**
 * The placements this release names, the app's `Placement` keys.
 */
export const Placements = ['shelf_button', 'shelf_flyer', 'copy_ready', 'store_top'] as const
export type Placement = (typeof Placements)[number]

/**
 * The short lines a promo can carry, the app's `PromoTag` keys. An unknown one is no tag.
 */
export const PromoTags = ['new', 'pick', 'back', 'none'] as const
export type PromoTag = (typeof PromoTags)[number]

/**
 * Who a promo is for, the app's `Audience` keys. A promo with an unknown one is dropped.
 */
export const Audiences = ['anyone', 'guest', 'member'] as const
export type Audience = (typeof Audiences)[number]

/**
 * The shelf button's styles this release builds. An unknown one is the foot.
 */
export const ShelfButtonStyles = ['foot'] as const

/**
 * The styles each placement knows. A style on any other placement is an error at publish.
 */
export const PlacementStyles: Record<Placement, readonly string[]> = {
  shelf_button: ShelfButtonStyles,
  shelf_flyer: [],
  copy_ready: [],
  store_top: [],
}

export const PlacementConfig = z
  .object({
    enabled: nullAsAbsent(z.boolean().default(true)),
    /**
     * Read by its placement alone, which names the styles it knows.
     */
    style: nullAsAbsent(z.string().optional()),
  })
  .meta({ id: 'PlacementConfig', description: 'One surface: on or off, and its variant.' })
export type PlacementConfig = z.output<typeof PlacementConfig>

export const Promo = z
  .object({
    /**
     * A promo run again under a new id shows again to those who put the old one away.
     */
    id: z.string(),
    /**
     * A store target as text: `store`, `card`, `own_the_store`, `kind:<k>`, `bundle:<k>`, `pack:<Name>`.
     */
    target: z.string(),
    placements: nullAsAbsent(z.array(z.string()).default([])),
    tag: nullAsAbsent(z.string().default('none')),
    audience: nullAsAbsent(z.string().default('anyone')),
    from: nullAsAbsent(instant.optional()),
    /**
     * The end of the window, which is not in it.
     */
    to: nullAsAbsent(instant.optional()),
    dismissible: nullAsAbsent(z.boolean().default(true)),
    /**
     * False: a tap that follows the promo puts it away. True: it stays until bought.
     */
    keepAfterTap: nullAsAbsent(z.boolean().default(false)),
  })
  .meta({ id: 'Promo', description: 'Something promoted on one or more placements.' })
export type Promo = z.output<typeof Promo>

export const StoreDisplay = z
  .object({
    /**
     * By placement key. A placement missing here keeps the app's default for it.
     */
    placements: skippingRecord(PlacementConfig),
    /**
     * In priority order: for a placement, the first that survives the app's checks wins.
     */
    promos: skipping(Promo),
    /**
     * Store targets in the order the store's own screen highlights them.
     */
    featured: skipping(z.string()),
  })
  .meta({ id: 'StoreDisplay', description: "What the store's entry points show." })
export type StoreDisplay = z.output<typeof StoreDisplay>

export const Assignment = z
  .object({
    key: z.string(),
    variant: z.string(),
  })
  .meta({ id: 'Assignment', description: "An experiment's arm the server put this install in. Only reported." })
export type Assignment = z.output<typeof Assignment>

export const RemoteConfig = z
  .object({
    schema: orAbsent(z.int32().default(1)),
    store: z.preprocess((value) => (isObject(value) ? value : undefined), StoreDisplay.prefault({})),
    experiments: skipping(Assignment),
  })
  .meta({ id: 'RemoteConfig', title: 'The store display config, as served' })
export type RemoteConfig = z.output<typeof RemoteConfig>

/**
 * The document an empty one reads as, which the app compiles in as its own.
 */
export const DefaultRemoteConfig: RemoteConfig = RemoteConfig.parse({})

/**
 * `input` as a document, as the app's `RemoteConfig.parse`, or null when it is not a JSON object at
 * all. Null and not the default, so that a document that cannot be read never replaces a good one:
 * a caller that wants the default says so.
 */
export function parseRemoteConfig(input: unknown): RemoteConfig | null {
  if (!isObject(input)) return null
  const result = RemoteConfig.safeParse(input)
  return result.success ? result.data : null
}

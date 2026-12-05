import { z } from 'zod'
import catalogJson from '../../../contract/catalog.json' with { type: 'json' }

/*
 * Lists what the store sells, read from `contract/catalog.json` at the repo root. The app's `Pack`
 * enum and `StoreItem.all` are the source. A Kotlin test fails when the file differs from them, so
 * adding a pack to the app without updating the file fails CI.
 */

/**
 * Pack kinds, as targets write them, in the order the store lists them.
 */
export const PackKinds = ['decks', 'formats', 'sleeves', 'sounds'] as const
export type PackKind = (typeof PackKinds)[number]

export const CatalogPack = z.object({
  /**
   * Permanent `Pack` enum name, as `pack:<name>` targets write it.
   */
  name: z.string().min(1),
  kind: z.enum(PackKinds),
  /**
   * Comes with the app, so it is never sold and no target can name it.
   */
  included: z.boolean(),
  /**
   * Comes with the membership card, so it is never sold on its own and no target can name it.
   */
  members: z.boolean(),
  /**
   * False until the pack's content is built. The store lists and counts only what is available.
   */
  available: z.boolean(),
  /**
   * Store product id, null for a pack that comes with the app or with the card.
   */
  product: z.string().min(1).nullable(),
})
export type CatalogPack = z.infer<typeof CatalogPack>

/**
 * Describes a sold item that is not a single pack: the card, Own the Store and each kind's bundle.
 */
export const CatalogItem = z.object({
  target: z.string().min(1),
  product: z.string().min(1),
})
export type CatalogItem = z.infer<typeof CatalogItem>

export const Catalog = z.object({
  kinds: z.array(z.enum(PackKinds)),
  packs: z.array(CatalogPack),
  items: z.array(CatalogItem),
})
export type Catalog = z.infer<typeof Catalog>

export const catalog: Catalog = Catalog.parse(catalogJson)

/**
 * Lists the packs a target may name: every pack that comes neither with the app nor with the card.
 */
export const soldPacks: readonly CatalogPack[] = catalog.packs.filter((pack) => !pack.included && !pack.members)

import { type CatalogPack, type PackKind, PackKinds, soldPacks } from './catalog'

const CategoryPrefix = 'kind:'
const BundlePrefix = 'bundle:'
const PackPrefix = 'pack:'

/**
 * Names what a promo is about and what a tap on it opens. Mirrors the app's `StoreTarget`. `store`
 * and `category` are places. The rest are things sold.
 */
export type StoreTarget =
  | { type: 'store'; text: 'store' }
  | { type: 'card'; text: 'card' }
  | { type: 'own_the_store'; text: 'own_the_store' }
  | { type: 'category'; text: string; kind: PackKind }
  | { type: 'bundle'; text: string; kind: PackKind }
  | { type: 'pack'; text: string; pack: CatalogPack }

const kindOf = (key: string): PackKind | undefined => PackKinds.find((kind) => kind === key)

/**
 * Parses `text` as a target. Returns null for one this release does not know: an unknown
 * form, a kind that is not one of `PackKinds`, a pack name that is not in the catalog, or a
 * pack that comes with the app. Uses the same grammar as the app's `StoreTarget.parse`, to
 * check a promo at publish.
 */
export function parseTarget(text: string): StoreTarget | null {
  if (text === 'store') return { type: 'store', text }
  if (text === 'card') return { type: 'card', text }
  if (text === 'own_the_store') return { type: 'own_the_store', text }
  if (text.startsWith(CategoryPrefix)) {
    const kind = kindOf(text.slice(CategoryPrefix.length))
    return kind === undefined ? null : { type: 'category', text, kind }
  }
  if (text.startsWith(BundlePrefix)) {
    const kind = kindOf(text.slice(BundlePrefix.length))
    return kind === undefined ? null : { type: 'bundle', text, kind }
  }
  if (text.startsWith(PackPrefix)) {
    const name = text.slice(PackPrefix.length)
    const pack = soldPacks.find((sold) => sold.name === name)
    return pack === undefined ? null : { type: 'pack', text, pack }
  }
  return null
}

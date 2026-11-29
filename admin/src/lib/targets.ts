import { type PackKind, PackKinds, parseTarget, type StoreTarget, soldPacks } from '@pocketvcr/shared'
import { AppStrings, packStrings } from './app-strings'

/*
 * Names a promo's target for the operator to pick. Targets come from the catalog (`catalog`,
 * `parseTarget` in `@pocketvcr/shared`) and are named as the app's store names them
 * (`StoreTarget.storeName` and `storeLine` in the app). A pack that comes with the app is never
 * offered, since no target can name it.
 */

const KindLabel: Record<PackKind, string> = {
  decks: AppStrings.store_packs_decks,
  formats: AppStrings.store_packs_formats,
  sleeves: AppStrings.store_packs_sleeves,
  sounds: AppStrings.store_packs_sounds,
}

const KindTagline: Record<PackKind, string> = {
  decks: AppStrings.category_decks_tagline,
  formats: AppStrings.category_formats_tagline,
  sleeves: AppStrings.category_sleeves_tagline,
  sounds: AppStrings.category_sounds_tagline,
}

const BundleTitle: Record<PackKind, string> = {
  decks: AppStrings.bundle_title_decks,
  formats: AppStrings.bundle_title_formats,
  sleeves: AppStrings.bundle_title_sleeves,
  sounds: AppStrings.bundle_title_sounds,
}

/**
 * Returns the name the app's store gives `target`.
 */
export function targetName(target: StoreTarget): string {
  switch (target.type) {
    case 'store':
      return AppStrings.store_title
    case 'card':
      return AppStrings.store_card_name
    case 'own_the_store':
      return AppStrings.store_own_title
    case 'category':
      return KindLabel[target.kind]
    case 'bundle':
      return BundleTitle[target.kind]
    case 'pack':
      return packStrings(target.pack.name)?.name ?? target.pack.name
  }
}

/**
 * Returns the line under the name in the app's store row. Own the Store addresses a
 * `member` as a member.
 */
export function targetLine(target: StoreTarget, member: boolean): string {
  switch (target.type) {
    case 'store':
      return AppStrings.store_tagline
    case 'card':
      return AppStrings.store_card_line
    case 'own_the_store':
      return member ? AppStrings.store_own_member : AppStrings.store_own_guest
    case 'category':
    case 'bundle':
      return KindTagline[target.kind]
    case 'pack':
      return packStrings(target.pack.name)?.line ?? ''
  }
}

/**
 * Names `text` for the operator: the app's name, plus the kind of thing where that helps.
 */
export function describeTarget(text: string): string {
  const target = parseTarget(text)
  if (target === null) return `${text} (not in this release's catalog)`
  switch (target.type) {
    case 'category':
      return `${targetName(target)} page`
    case 'pack':
      return `${targetName(target)} (${KindLabel[target.pack.kind].toLowerCase()} pack)`
    default:
      return targetName(target)
  }
}

export type TargetOption = { value: string; label: string }
export type TargetGroup = { label: string; options: TargetOption[] }

const option = (value: string): TargetOption => {
  const target = parseTarget(value)
  return { value, label: target === null ? value : targetName(target) }
}

/**
 * Lists every target a promo can name, in groups: the places, the things sold whole,
 * then the packs by kind.
 */
export const TargetGroups: TargetGroup[] = [
  {
    label: 'Places',
    options: [
      { value: 'store', label: `${AppStrings.store_title}: its front page` },
      ...PackKinds.map((kind) => ({ value: `kind:${kind}`, label: `${KindLabel[kind]}: the kind's page` })),
    ],
  },
  { label: 'The card and Own the Store', options: [option('card'), option('own_the_store')] },
  { label: 'Bundles', options: PackKinds.map((kind) => option(`bundle:${kind}`)) },
  ...PackKinds.map((kind) => ({
    label: `${KindLabel[kind]} packs`,
    options: soldPacks.filter((pack) => pack.kind === kind).map((pack) => option(`pack:${pack.name}`)),
  })),
]

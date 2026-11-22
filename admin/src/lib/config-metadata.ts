import { type Placement, PlacementStyles } from '@pocketvcr/shared'

/**
 * What the placements screen says about each placement and how it edits it. A placement the schema
 * names (`Placements`) needs an entry here, or `config-metadata.test.ts` fails: a new placement is a
 * schema field and one entry.
 */
export type PlacementMetadata = {
  key: Placement
  title: string
  /** What the surface is and where the app draws it, in the operator's words. */
  description: string
  /** What the app does when the document has no entry for it. */
  appDefault: string
  /** The styles the placement knows (`PlacementStyles`), each with its words. Empty: no style to pick. */
  styles: { value: string; label: string }[]
}

/** The words for each style a placement knows. */
const StyleLabels: Record<string, string> = {
  foot: 'At the end of the foot strip, beside "Add a video"',
}

const stylesOf = (key: Placement) =>
  PlacementStyles[key].map((value) => ({ value, label: StyleLabels[value] ?? value }))

export const PlacementMetadata: Record<Placement, PlacementMetadata> = {
  shelf_button: {
    key: 'shelf_button',
    title: 'Store button on the shelf',
    description:
      'The round store button on the shelf. A promo on it puts a "New" tag on the button until the store is next opened; the button always opens the store.',
    appDefault: 'On, at the foot.',
    styles: stylesOf('shelf_button'),
  },
  shelf_flyer: {
    key: 'shelf_flyer',
    title: 'Flyer on the shelf',
    description: 'A row over the tapes that names what a promo is about and opens it. With no promo there is no flyer.',
    appDefault: 'On, and empty until a promo is on it.',
    styles: stylesOf('shelf_flyer'),
  },
  copy_ready: {
    key: 'copy_ready',
    title: "Offer on the copy's done step",
    description:
      'The row under the save buttons when a copy is ready. With no promo it offers a guest the membership card, and a member nothing.',
    appDefault: 'On: the card for guests.',
    styles: stylesOf('copy_ready'),
  },
  store_top: {
    key: 'store_top',
    title: 'Top of the store',
    description:
      'The top of the store itself. This release draws nothing here from a promo: the store keeps its Own the Store banner.',
    appDefault: 'On, showing the Own the Store banner.',
    styles: stylesOf('store_top'),
  },
}

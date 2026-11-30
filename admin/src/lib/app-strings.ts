/**
 * Holds the app's own words that the preview prints, copied from its string files so the operator
 * sees the words that ship: `mobile/core/composeResources/values/strings_store_display.xml`,
 * `strings_membership.xml`, `strings_packs.xml`, `strings_export.xml` and `strings.xml`. Each key
 * is the string's name there. Copy a change to one of those strings here by hand.
 * app-strings.test.ts fails until you do.
 */
export const AppStrings = {
  shelf_title: 'Your tapes',
  shelf_add: 'Add a video',
  shelf_store: 'The store',
  shelf_store_new: 'New',
  store_tag_new: 'New in the store',
  store_tag_pick: 'Staff pick',
  store_tag_back: 'Back in stock',
  flyer_put_away: 'Put the flyer away',
  store_title: 'The store',
  store_blurb: 'Decks, formats, sleeves and sounds to make your tapes your own.',
  store_own_title: 'Own the store',
  store_own_guest: 'Get the card and every pack.',
  store_own_member: 'Get everything you do not have yet, and every pack to come.',
  store_card_name: 'Membership card',
  store_card_line: 'Unlimited shelf, 1080p, no watermark',
  store_packs_decks: 'Decks',
  store_packs_formats: 'Formats',
  store_packs_sleeves: 'Sleeves',
  store_packs_sounds: 'Sounds',
  category_decks_tagline: 'Swap in a new television, deck and remote. Yours to keep.',
  category_formats_tagline: 'Play your tapes as another kind of tape, with its own picture and on-screen text.',
  category_sleeves_tagline: 'Dress your tapes in printed genre sleeves, with stickers for the label.',
  category_sounds_tagline: "Hear another deck's clunks and whirrs.",
  bundle_title_decks: 'Every deck',
  bundle_title_formats: 'Every format',
  bundle_title_sleeves: 'Every sleeve pack',
  bundle_title_sounds: 'Every sound pack',
  export_title_done: "Copy's ready",
  export_done: 'Done',
  export_offer_card_title: 'Lose the watermark',
  export_offer_card_line: 'Membership card: 1080p, unlimited shelf',
  pack_rec_room_name: 'The Rec Room',
  pack_rec_room_line: '1978. Woodgrain console, top-loader',
  pack_combo_name: 'The Combo',
  pack_combo_line: '1996. Television and deck in one box',
  pack_camcorder_name: 'The Camcorder',
  pack_camcorder_line: '1994. Flip-out screen, tape door',
  pack_edit_bay_name: 'The Edit Bay',
  pack_edit_bay_line: '1989. Studio monitor, jog wheel',
  pack_betamax_name: 'Betamax',
  pack_betamax_line: 'Sharper and cooler, a thin noise bar',
  pack_hi8_name: 'Hi8 camcorder',
  pack_hi8_line: 'Warm, bright, with a date stamp',
  pack_cctv_name: 'CCTV',
  pack_cctv_line: 'Grey, hard and time-stamped',
  pack_broadcast_name: 'Broadcast',
  pack_broadcast_line: 'Clean and loud, as seen on TV',
  pack_horror_sleeves_name: 'Horror',
  pack_horror_sleeves_line: '4 sleeves, 6 stickers',
  pack_action_sleeves_name: 'Action',
  pack_action_sleeves_line: '4 sleeves, 6 stickers',
  pack_workout_sleeves_name: 'Workout',
  pack_workout_sleeves_line: '4 sleeves, 6 stickers',
  pack_wedding_sleeves_name: 'Wedding',
  pack_wedding_sleeves_line: '4 sleeves, 6 stickers',
  pack_top_loader_sounds_name: 'Rec Room',
  pack_top_loader_sounds_line: 'Heavy keys and a loud motor',
  pack_combo_sounds_name: 'Combo',
  pack_combo_sounds_line: 'A quiet front slot and a soft motor',
  pack_camcorder_sounds_name: 'Camcorder',
  pack_camcorder_sounds_line: 'A tape door and a small, busy motor',
  pack_edit_bay_sounds_name: 'Edit bay',
  pack_edit_bay_sounds_line: 'A studio deck threading, shuttling and humming',
} as const

export type AppString = keyof typeof AppStrings

/**
 * Builds the string name of a pack's `<name>_name` and `<name>_line` from its `Pack` enum name, the
 * way the app's `Pack.title` and `Pack.line` map them (`ui/copy/PackNames.kt`): `HorrorSleeves`
 * gives `pack_horror_sleeves`, `TopLoaderSounds` gives `pack_top_loader_sounds`.
 */
export const packStringKey = (pack: string): string =>
  `pack_${pack.replace(/([a-z0-9])([A-Z])/g, '$1_$2').toLowerCase()}`

/**
 * Returns a pack's name and line as the app prints them, or null for a pack
 * this copy does not have.
 */
export function packStrings(pack: string): { name: string; line: string } | null {
  const key = packStringKey(pack)
  const strings = AppStrings as Record<string, string>
  const name = strings[`${key}_name`]
  const line = strings[`${key}_line`]
  return name === undefined || line === undefined ? null : { name, line }
}

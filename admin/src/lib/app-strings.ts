const stringFiles = import.meta.glob<string>(
  '../../../mobile/core/composeResources/values/{strings,strings_export,strings_membership,strings_packs,strings_store_display}.xml',
  { query: '?raw', import: 'default', eager: true },
)

/**
 * Returns the text of a `<string>` as the app prints it. Undoes the XML entities and the escapes
 * Compose Multiplatform resources read (`\n`, `\t`, `\uXXXX`, and a backslash before a quote).
 */
function printed(text: string): string {
  return text
    .replace(/\\u([0-9a-fA-F]{4})/g, (_, hex: string) => String.fromCharCode(Number.parseInt(hex, 16)))
    .replace(/\\n/g, '\n')
    .replace(/\\t/g, '\t')
    .replace(/\\(['"\\])/g, '$1')
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/&quot;/g, '"')
    .replace(/&apos;/g, "'")
    .replace(/&amp;/g, '&')
}

function readStrings(): Map<string, string> {
  const strings = new Map<string, string>()
  for (const xml of Object.values(stringFiles)) {
    for (const [, name, text] of xml.matchAll(/<string\s+name="([^"]+)"[^>]*>([\s\S]*?)<\/string>/g)) {
      if (name !== undefined && text !== undefined) strings.set(name, printed(text))
    }
  }
  return strings
}

/**
 * Names the app's strings that the preview prints. Add a name here to print another one.
 */
export const AppStringNames = [
  'shelf_title',
  'shelf_add',
  'shelf_store',
  'shelf_store_new',
  'store_tag_new',
  'store_tag_pick',
  'store_tag_back',
  'flyer_put_away',
  'store_title',
  'store_blurb',
  'store_own_title',
  'store_own_guest',
  'store_own_member',
  'store_card_name',
  'store_card_line',
  'store_packs_decks',
  'store_packs_formats',
  'store_packs_sleeves',
  'store_packs_sounds',
  'category_decks_tagline',
  'category_formats_tagline',
  'category_sleeves_tagline',
  'category_sounds_tagline',
  'bundle_title_decks',
  'bundle_title_formats',
  'bundle_title_sleeves',
  'bundle_title_sounds',
  'export_title_done',
  'export_fresh_copy',
  'export_offer_card_title',
  'export_offer_card_line',
  'pack_rec_room_name',
  'pack_rec_room_line',
  'pack_combo_name',
  'pack_combo_line',
  'pack_camcorder_name',
  'pack_camcorder_line',
  'pack_edit_bay_name',
  'pack_edit_bay_line',
  'pack_betamax_name',
  'pack_betamax_line',
  'pack_hi8_name',
  'pack_hi8_line',
  'pack_cctv_name',
  'pack_cctv_line',
  'pack_broadcast_name',
  'pack_broadcast_line',
  'pack_horror_sleeves_name',
  'pack_horror_sleeves_line',
  'pack_action_sleeves_name',
  'pack_action_sleeves_line',
  'pack_workout_sleeves_name',
  'pack_workout_sleeves_line',
  'pack_wedding_sleeves_name',
  'pack_wedding_sleeves_line',
  'pack_top_loader_sounds_name',
  'pack_top_loader_sounds_line',
  'pack_combo_sounds_name',
  'pack_combo_sounds_line',
  'pack_camcorder_sounds_name',
  'pack_camcorder_sounds_line',
  'pack_edit_bay_sounds_name',
  'pack_edit_bay_sounds_line',
] as const

export type AppString = (typeof AppStringNames)[number]

const app = readStrings()

/**
 * Holds the app's own words that the preview prints, read from its string files when the dashboard
 * is built, so the operator sees the words that ship. Each key is the string's name there. A name
 * the app no longer has prints as the name itself, and app-strings.test.ts fails for it.
 */
export const AppStrings: Readonly<Record<AppString, string>> = Object.fromEntries(
  AppStringNames.map((name) => [name, app.get(name) ?? name]),
) as Record<AppString, string>

/**
 * Tells whether the app's string files have `name`.
 */
export const hasAppString = (name: string): boolean => app.has(name)

/**
 * Builds the string name of a pack's `<name>_name` and `<name>_line` from its `Pack` enum name, the
 * way the app's `Pack.title` and `Pack.line` map them (`ui/copy/PackNames.kt`): `HorrorSleeves`
 * gives `pack_horror_sleeves`, `TopLoaderSounds` gives `pack_top_loader_sounds`.
 */
export const packStringKey = (pack: string): string =>
  `pack_${pack.replace(/([a-z0-9])([A-Z])/g, '$1_$2').toLowerCase()}`

/**
 * Returns a pack's name and line as the app prints them, or null for a pack
 * the preview does not print.
 */
export function packStrings(pack: string): { name: string; line: string } | null {
  const key = packStringKey(pack)
  const strings = AppStrings as Record<string, string>
  const name = strings[`${key}_name`]
  const line = strings[`${key}_line`]
  return name === undefined || line === undefined ? null : { name, line }
}

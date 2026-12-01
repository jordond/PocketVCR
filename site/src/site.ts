/**
 * Holds what the page, its metadata, llms.txt and the tests all read. To go live with a
 * store, change it here.
 */
export const site = {
  name: 'PocketVCR',
  url: 'https://pocketvcr.com',
  title: 'PocketVCR: your camera roll, straight to VHS',
  description:
    'PocketVCR turns the videos on your phone into VHS tapes. Pop one in, press play, then export and share.',
  locale: 'en_US',
  themeColor: '#ffd400',
  ogImage: '/og.png',
  ogImageAlt: "A pink VHS cassette beside the words: Shot today. Taped in '89.",
  /**
   * App Store listing URL, or null until the app is listed. Its button then says it is coming soon.
   */
  appStoreUrl: 'https://apps.apple.com/app/id6838862859' as string | null,
  playStoreUrl: 'https://play.google.com/store/apps/details?id=com.pocketvcr' as string | null,
  sourceUrl: 'https://github.com/jordond/PocketVCR',
  privacyUrl: '/privacy',
  termsUrl: '/terms',
  deletionUrl: '/data-deletion',
  helpUrl: '/help',
  contactEmail: 'contact@pocketvcr.com',
  privacyEmail: 'privacy@pocketvcr.com',
}

export type Store = { name: string; kind: 'apple' | 'google'; url: string | null }

/**
 * Lists the stores in the order the page shows them. A store with no `url` is not live yet.
 */
export const stores: readonly Store[] = [
  { name: 'App Store', kind: 'apple', url: site.appStoreUrl },
  { name: 'Google Play', kind: 'google', url: site.playStoreUrl },
]

export const liveStores = (): (Store & { url: string })[] =>
  stores.filter((store): store is Store & { url: string } => store.url !== null)

/**
 * Lists the legal pages in the order the footer and each page's own links show them.
 */
export const legal = {
  /**
   * Date the three pages last changed. They change together, so they share it.
   */
  updated: '2026-11-29',
  pages: [
    { href: site.privacyUrl, label: 'Privacy', title: 'Privacy policy' },
    { href: site.termsUrl, label: 'Terms', title: 'Terms and conditions' },
    { href: site.deletionUrl, label: 'Delete your data', title: 'Delete your data' },
  ],
}

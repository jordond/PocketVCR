/** What the page, its metadata, llms.txt and the tests all read. Going live with a store is a change here. */
export const site = {
  name: 'PocketVCR',
  url: 'https://pocketvcr.com',
  title: 'PocketVCR: your videos, on tape',
  description:
    'PocketVCR turns the videos on your phone into VHS tapes. Pop one in, work the deck, then export and share.',
  locale: 'en_US',
  themeColor: '#ffd400',
  ogImage: '/og.png',
  ogImageAlt: 'A pink VHS cassette beside the words: Your videos, on tape.',
  appStoreUrl: '#',
  playStoreUrl: '#',
  privacyUrl: '/privacy',
  termsUrl: '/terms',
  deletionUrl: '/data-deletion',
  helpUrl: '/help',
  contactEmail: 'contact@pocketvcr.com',
  privacyEmail: 'privacy@pocketvcr.com',
}

/** The legal pages, in the order the footer and each page's own links list them. */
export const legal = {
  /** The date the three pages were last changed. They change together, so they share it. */
  updated: '2026-11-21',
  pages: [
    { href: site.privacyUrl, label: 'Privacy', title: 'Privacy policy' },
    { href: site.termsUrl, label: 'Terms', title: 'Terms and conditions' },
    { href: site.deletionUrl, label: 'Delete your data', title: 'Delete your data' },
  ],
}

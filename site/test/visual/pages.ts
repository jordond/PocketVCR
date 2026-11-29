/**
 * Lists every page in the order the preview comment shows them: the first
 * expanded, the rest folded.
 */
export const PAGES = [
  { name: 'home', path: '/', title: 'Home page' },
  { name: 'help', path: '/help', title: 'Help page' },
  { name: '404', path: '/no-such-page', title: '404 page' },
  { name: 'privacy', path: '/privacy', title: 'Privacy policy' },
  { name: 'terms', path: '/terms', title: 'Terms and conditions' },
  { name: 'data-deletion', path: '/data-deletion', title: 'Delete your data' },
] as const

// Lists the two sizes the design was drawn at.
export const VIEWS = [
  { name: 'desktop', width: 1440, height: 1060, scale: 1, shown: 480 },
  { name: 'mobile', width: 390, height: 844, scale: 2, shown: 200 },
] as const

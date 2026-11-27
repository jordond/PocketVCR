import type {
  AnalyticsMetricId,
  AnalyticsPage,
  AnalyticsPlatform,
  AnalyticsRange,
  AnalyticsUnit,
} from '@pocketvcr/shared'

/** The pages of the analytics, as the tabs name them. */
export const PageWords: Record<AnalyticsPage, string> = {
  overview: 'Overview',
  users: 'Users',
  engagement: 'Engagement',
  retention: 'Retention',
  funnels: 'Funnels',
  revenue: 'Revenue',
  features: 'Features',
  platform: 'Platform',
}

export const RangeWords: Record<AnalyticsRange, string> = { '7d': '7 days', '30d': '30 days', '90d': '90 days' }
export const PlatformWords: Record<AnalyticsPlatform, string> = { all: 'All', android: 'Android', ios: 'iOS' }

/** Each metric's title, and where it needs one, what its numbers mean. */
export const MetricWords: Record<AnalyticsMetricId, { title: string; note?: string }> = {
  'overview.tiles': { title: 'In this window' },
  'overview.activeDevices': { title: 'Active devices a day' },
  'overview.activation': {
    title: 'New devices, to a copy',
    note: 'Of the devices first opened in the window, how many did each.',
  },
  'overview.platforms': { title: 'Platforms' },
  'users.tiles': { title: 'Devices' },
  'users.newDevices': { title: 'New devices a day' },
  'users.standing': { title: 'Standing', note: 'A device that changed standing in the window is counted under each.' },
  'users.forms': { title: 'Form factor' },
  'users.languages': { title: 'Language' },
  'engagement.tiles': { title: 'How often' },
  'engagement.daysActive': {
    title: 'Days active of the last 28',
    note: 'How many devices were active on that many days.',
  },
  'engagement.topScreens': { title: 'Screens' },
  'engagement.lastScreens': { title: 'Where sessions end' },
  'engagement.deck': {
    title: 'At the deck',
    note: 'A sitting is counted when the tape comes out, so a play the system ended has none.',
  },
  'engagement.watched': { title: 'Watched in a sitting' },
  'retention.days': {
    title: 'Came back',
    note: 'Of the devices first opened in the window and old enough, the share active that many days later.',
  },
  'retention.weekly': { title: 'By week of first open', note: 'Weeks run Monday to Sunday, UTC.' },
  'funnels.activation': {
    title: 'New devices, to a copy',
    note: 'Of the devices first opened in the window, how many did each.',
  },
  'funnels.export': { title: 'Copies' },
  'funnels.exportOutcomes': { title: 'How copies ended' },
  'funnels.exportErrors': { title: 'Why copies failed' },
  'funnels.store': { title: 'Store, to a purchase' },
  'funnels.doors': { title: 'Doors into the store' },
  'funnels.gates': { title: 'Gates' },
  'funnels.promos': { title: 'Promos' },
  'revenue.totals': { title: 'From RevenueCat' },
  'revenue.items': { title: 'What was bought' },
  'revenue.purchaseOutcomes': { title: 'How purchases ended' },
  'revenue.purchaseFailures': { title: 'Why purchases failed' },
  'revenue.restores': { title: 'Restores' },
  'revenue.experiments': {
    title: 'Devices in each arm',
    note: 'The denominator of an experiment’s results: devices that opened the app in that arm.',
  },
  'features.look': { title: 'Picture controls moved' },
  'features.label': { title: 'Label parts changed' },
  'features.exportQuality': { title: 'Copy quality' },
  'features.exportOptions': { title: 'Copy options' },
  'features.edits': { title: 'Tape edits' },
  'features.settings': { title: 'Settings changed' },
  'features.deckStyles': { title: 'Deck styles chosen' },
  'features.soundSets': { title: 'Sound sets chosen' },
  'features.appIcons': { title: 'App icons chosen' },
  'platform.versions': { title: 'App versions' },
  'platform.os': { title: 'Operating systems' },
  'platform.failures': { title: 'Failures a day' },
  'platform.devices': { title: 'Devices by model' },
}

/** A key as the api writes it, in words: `copy_made` is "Copy made". */
export function words(key: string): string {
  const spaced = key.replace(/_/g, ' ')
  return spaced.charAt(0).toUpperCase() + spaced.slice(1)
}

const Whole = new Intl.NumberFormat('en', { maximumFractionDigits: 0 })
const Fraction = new Intl.NumberFormat('en', { maximumFractionDigits: 1 })
const Percent = new Intl.NumberFormat('en', { style: 'percent', maximumFractionDigits: 1 })
const Dollars = new Intl.NumberFormat('en', { style: 'currency', currency: 'USD' })

/** A value in its unit. Null, which is a share of nothing, is a dash. */
export function show(value: number | null, unit: AnalyticsUnit | 'text'): string {
  if (value === null) return '–'
  if (unit === 'percent') return Percent.format(value)
  if (unit === 'usd') return Dollars.format(value)
  if (unit === 'ratio') return Fraction.format(value)
  return Whole.format(value)
}

/** How [value] compares with [previous], in words, or null where there is nothing to compare. */
export function change(value: number | null, previous: number | null, unit: AnalyticsUnit): string | null {
  if (value === null || previous === null) return null
  if (unit === 'percent') {
    const points = (value - previous) * 100
    if (Math.abs(points) < 0.05) return 'No change'
    return `${points > 0 ? 'Up' : 'Down'} ${Fraction.format(Math.abs(points))} points`
  }
  if (previous === 0) return value === 0 ? 'No change' : 'Up from none'
  const ratio = (value - previous) / previous
  if (Math.abs(ratio) < 0.0005) return 'No change'
  return `${ratio > 0 ? 'Up' : 'Down'} ${Percent.format(Math.abs(ratio))}`
}

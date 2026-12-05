import type {
  AnalyticsMetricId,
  AnalyticsPage,
  AnalyticsPlatform,
  AnalyticsRange,
  AnalyticsUnit,
} from '@pocketvcr/shared'
import { dollars, fraction, NoValue, percent, whole } from '../../lib/format'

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

/**
 * Title of each metric and, where needed, a note on what its numbers mean.
 */
export const MetricWords: Record<AnalyticsMetricId, { title: string; note?: string }> = {
  'overview.tiles': { title: 'In this window' },
  'overview.activeDevices': { title: 'Active devices a day' },
  'overview.activation': {
    title: 'New devices, to a copy',
    note: 'Counts how many of the devices first opened in the window reached each step.',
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
    note: 'Counts the devices that were active on that many days.',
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
    note: 'Shows the share of devices first opened in the window, and old enough, that were active that many days later.',
  },
  'retention.weekly': { title: 'By week of first open', note: 'Weeks run Monday to Sunday, UTC.' },
  'funnels.activation': {
    title: 'New devices, to a copy',
    note: 'Counts how many of the devices first opened in the window reached each step.',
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
    note: "Counts the devices that opened the app in each arm. An experiment's results use this as the denominator.",
  },
  'features.look': { title: 'Picture controls moved' },
  'features.label': { title: 'Label parts changed' },
  'features.exportQuality': { title: 'Copy quality' },
  'features.exportFormat': { title: 'Copy format' },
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

/**
 * Converts a key as the api writes it to words: `copy_made` gives "Copy made".
 */
export function keyLabel(key: string): string {
  const spaced = key.replace(/_/g, ' ')
  return spaced.charAt(0).toUpperCase() + spaced.slice(1)
}

/**
 * Formats a value in its unit. Null, a share of nothing, gives a dash.
 */
export function formatValue(value: number | null, unit: AnalyticsUnit | 'text'): string {
  if (value === null) return NoValue
  if (unit === 'percent') return percent(value)
  if (unit === 'usd') return dollars(value)
  if (unit === 'ratio') return fraction(value)
  return whole(value)
}

/**
 * Describes how `value` compares with `previous`, in words, or returns null when there
 * is nothing to compare.
 */
export function describeChange(value: number | null, previous: number | null, unit: AnalyticsUnit): string | null {
  if (value === null || previous === null) return null
  if (unit === 'percent') {
    const points = (value - previous) * 100
    if (Math.abs(points) < 0.05) return 'No change'
    return `${points > 0 ? 'Up' : 'Down'} ${fraction(Math.abs(points))} points`
  }
  if (previous === 0) return value === 0 ? 'No change' : 'Up from none'
  const ratio = (value - previous) / previous
  if (Math.abs(ratio) < 0.0005) return 'No change'
  return `${ratio > 0 ? 'Up' : 'Down'} ${percent(Math.abs(ratio))}`
}

import type { AdminExperimentResults } from '@pocketvcr/shared'

/** One row of the results table: an arm, or what fell outside every arm. */
export type ResultRow = {
  /** The variant, or null for the row of what is in no arm. */
  variant: string | null
  purchases: number
  revenue: number | null
  customers: number | null
  /** Purchases per new customer, or null when there are no customers or no count of them. */
  perCustomer: number | null
  /** The bar's length: this row's purchases as a share of the most any row has, 0 to 100. */
  bar: number
}

/**
 * The rows the panel draws: each arm in order, then "in no arm" when RevenueCat split anything under
 * a value that is no arm. The bars are scaled to the row with the most purchases.
 */
export function resultRows({ arms, other }: Pick<AdminExperimentResults, 'arms' | 'other'>): ResultRow[] {
  const all = [...arms, ...(other === null ? [] : [{ variant: null, ...other }])]
  const most = Math.max(0, ...all.map(({ purchases }) => purchases))
  return all.map(({ variant, purchases, revenue, customers }) => ({
    variant,
    purchases,
    revenue,
    customers,
    perCustomer: customers === null || customers === 0 ? null : purchases / customers,
    bar: most === 0 ? 0 : (purchases / most) * 100,
  }))
}

/** Whether nothing has been bought in any arm or outside them. */
export const noPurchases = (body: Pick<AdminExperimentResults, 'arms' | 'other'>): boolean =>
  body.arms.every(({ purchases }) => purchases === 0) && (body.other?.purchases ?? 0) === 0

const Dollars = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' })
const Count = new Intl.NumberFormat('en-US', { maximumFractionDigits: 0 })
const Ratio = new Intl.NumberFormat('en-US', { maximumFractionDigits: 3 })

export const showDollars = (value: number | null): string => (value === null ? 'Not split' : Dollars.format(value))
export const showCount = (value: number | null): string => (value === null ? 'Not split' : Count.format(value))
export const showRatio = (value: number | null): string => (value === null ? '—' : Ratio.format(value))

/** A whole day, `YYYY-MM-DD`, as `2 Nov 2026`, read in UTC as RevenueCat's days are. */
export function showDay(day: string): string {
  const at = Date.parse(`${day}T00:00:00Z`)
  if (Number.isNaN(at)) return day
  return new Intl.DateTimeFormat('en-GB', { timeZone: 'UTC', day: 'numeric', month: 'short', year: 'numeric' }).format(
    at,
  )
}

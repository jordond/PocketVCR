import type { AdminExperimentResults } from '@pocketvcr/shared'
import { dollars, fraction, NoValue, whole } from './format'

/**
 * One row of the results table: an arm, or what fell outside every arm.
 */
export type ResultRow = {
  /**
   * Variant, or null for the row that holds what is in no arm.
   */
  variant: string | null
  purchases: number
  revenue: number | null
  customers: number | null
  /**
   * Purchases per new customer, or null when there are no customers or no count of them.
   */
  perCustomer: number | null
  /**
   * Length of the bar: this row's purchases as a share of the largest row's, 0 to 100.
   */
  bar: number
}

/**
 * Returns the rows the panel draws: each arm in order, then "in no arm" when RevenueCat split
 * anything under a value that is no arm. Scales the bars to the row with the most purchases.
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

export const noPurchases = (body: Pick<AdminExperimentResults, 'arms' | 'other'>): boolean =>
  body.arms.every(({ purchases }) => purchases === 0) && (body.other?.purchases ?? 0) === 0

export const showDollars = (value: number | null): string => (value === null ? 'Not split' : dollars(value))
export const showCount = (value: number | null): string => (value === null ? 'Not split' : whole(value))
export const showRatio = (value: number | null): string => (value === null ? NoValue : fraction(value, 3))

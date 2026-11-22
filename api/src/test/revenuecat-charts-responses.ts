// RevenueCat chart answers for the tests, with `fetch` mocked: nothing here was fetched by an agent.
//
// What is known: the envelope and the unsplit `values` ({ cohort, measure, value, incomplete }, cohort
// in epoch seconds) are brewd's live answers (`~/dev/brewd/apps/api/src/test/revenuecat-charts-responses.ts`),
// the options shape and the 400 `parameter_error` are RevenueCat's API v2 reference.
//
// What is ASSUMED, until the owner's first real call: a split answer's `segments` is a list of
// descriptors (`display_name`, `is_other`, `is_total`, as the reference's sample shows) and each value
// names its segment by `segment`, an index into that list. The reader also takes `segment` as a name,
// and refuses any other shape as `upstream`.

/** 2026-11-19 and 2026-11-20, 00:00 UTC, in epoch seconds. */
export const Nov19 = 1_795_046_400
export const Nov20 = 1_795_132_800

const envelope = {
  object: 'chart_data',
  end_date: Nov20,
  filtering_allowed: true,
  last_computed_at: null,
  periods: null,
  resolution: 'day',
  segmenting_allowed: true,
  segments: null,
  segments_limit: null,
  start_date: Nov19,
  unsupported_params: null,
  user_selectors: {},
  yaxis_currency: 'USD',
}

const measure = (display_name: string, unit: string) => ({
  chartable: true,
  decimal_precision: 0,
  display_name,
  tabulable: true,
  unit,
})

const descriptor = (display_name: string, flags: { is_other?: boolean; is_total?: boolean } = {}) => ({
  display_name,
  unit: '#',
  decimal_precision: 0,
  scale: 'absolute',
  chartable: true,
  tabulable: true,
  is_total: flags.is_total ?? false,
  is_other: flags.is_other ?? false,
  nested_measures: [],
})

type Point = { cohort: number; measure: number; value: number | null; incomplete: boolean; segment?: number }

/** One value a day for each of [daily]'s segments, measure [measureIndex]. */
const split = (daily: number[][], measureIndex = 0, incompleteFrom?: number): Point[] =>
  [Nov19, Nov20].flatMap((cohort, day) =>
    daily.map((values, segment) => ({
      cohort,
      measure: measureIndex,
      segment,
      value: values[day] ?? 0,
      incomplete: incompleteFrom !== undefined && cohort >= incompleteFrom,
    })),
  )

/** `non-subscription_purchases` with no segment: 3 and 4 purchases. */
export const PurchasesUnsplit = {
  ...envelope,
  category: 'revenue',
  display_name: 'Non-subscription Purchases',
  measures: [measure('Purchases', '#')],
  values: [
    { cohort: Nov19, measure: 0, value: 3, incomplete: false },
    { cohort: Nov20, measure: 0, value: 4, incomplete: true },
  ],
  yaxis: '#',
}

/**
 * `non-subscription_purchases` split by `exp_flyer`: control 2 + 3, test 4 + 1, a value that is no arm
 * (`old`) 1 + 0, RevenueCat's own Other 0 + 1, and a total row the reader must not add again.
 * The second day is incomplete.
 */
export const PurchasesSplit = {
  ...envelope,
  category: 'revenue',
  display_name: 'Non-subscription Purchases',
  measures: [measure('Purchases', '#')],
  segments: [
    descriptor('control'),
    descriptor('test'),
    descriptor('old'),
    descriptor('Other', { is_other: true }),
    descriptor('Total', { is_total: true }),
  ],
  values: split(
    [
      [2, 3],
      [4, 1],
      [1, 0],
      [0, 1],
      [7, 5],
    ],
    0,
    Nov20,
  ),
  yaxis: '#',
}

/** `revenue` split the same way, two measures: revenue (the one read) and transactions. */
export const RevenueSplit = {
  ...envelope,
  category: 'revenue',
  display_name: 'Revenue',
  measures: [measure('Revenue', '$'), measure('Transactions', '#')],
  segments: [descriptor('control'), descriptor('test')],
  values: [
    ...split([
      [5.98, 8.97],
      [11.96, 2.99],
    ]),
    ...split(
      [
        [2, 3],
        [4, 1],
      ],
      1,
    ),
  ],
  yaxis: '$',
}

/** `customers_new` split the same way. */
export const CustomersSplit = {
  ...envelope,
  category: 'customers',
  display_name: 'New Customers',
  measures: [measure('New Customers', '#')],
  segments: [descriptor('control'), descriptor('test')],
  values: split([
    [50, 40],
    [45, 55],
  ]),
  yaxis: '#',
}

/** `GET .../charts/non-subscription_purchases/options`, offering the segments [ids]. */
export const optionsWith = (...ids: string[]) => ({
  object: 'chart_options',
  resolutions: [
    { id: '0', display_name: 'day' },
    { id: '1', display_name: 'week' },
  ],
  segments: ids.map((id) => ({ object: 'chart_segment_option', id, display_name: id, group_display_name: 'Customer' })),
  filters: [],
  user_selectors: {},
})

/** The 400 RevenueCat gives for a segment the chart does not offer. */
export const UnsupportedSegment = {
  object: 'error',
  type: 'parameter_error',
  message: 'Unsupported segment exp_flyer. Supported segments: country, store, product_identifier',
  retryable: false,
}

export const RateLimited = {
  object: 'error',
  type: 'rate_limit_error',
  message: 'Rate limit exceeded.',
  retryable: true,
}

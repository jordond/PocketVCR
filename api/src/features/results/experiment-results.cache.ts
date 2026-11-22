import { AdminExperimentResults, ResultsKvPrefix } from '@pocketvcr/shared'
import type { RcChart, RcSegmentOption } from '../../lib/revenuecat-charts'

/**
 * Every key the results keep in KV `CONFIG`, all under [ResultsKvPrefix], which is apart from the
 * stored document's `remote_config`: nothing that serves or lists the document can read one
 * (`experiment-results.cache.test.ts`).
 */
export const ResultsKey = {
  /**
   * An answer for one experiment over one window, mapped to the arms tagged [tag] ([variantsTag]), so
   * a publish that renames, adds or reorders an arm is not served the mapping before it.
   */
  results: (key: string, tag: string, from: string, to: string) => `${ResultsKvPrefix}exp:${key}:${tag}:${from}:${to}`,
  /**
   * The last failed read for the same, kept apart so a failure never overwrites the `ok` answer: the
   * `fail:` segment is none of `exp:`, `options:` and `refresh:`, whatever the experiment key.
   */
  failure: (key: string, tag: string, from: string, to: string) => `${ResultsKvPrefix}fail:${key}:${tag}:${from}:${to}`,
  /** The segments a chart offers, for a day. */
  options: (chart: RcChart) => `${ResultsKvPrefix}options:${chart}`,
  /** Set for a minute by a refresh, which another refresh of the same experiment then waits out. */
  refresh: (key: string) => `${ResultsKvPrefix}refresh:${key}`,
} as const

/** The first 12 hex digits of the SHA-256 of [variants] in order: which arms an answer was mapped to. */
export async function variantsTag(variants: string[]): Promise<string> {
  const digest = await crypto.subtle.digest('SHA-256', new TextEncoder().encode(JSON.stringify(variants)))
  return [...new Uint8Array(digest)]
    .slice(0, 6)
    .map((byte) => byte.toString(16).padStart(2, '0'))
    .join('')
}

/** How long a chart's segments are kept. */
const OptionsTtlSeconds = 86_400
/** How long a refresh holds off the next one. KV's shortest expiry is a minute. */
const RefreshTtlSeconds = 60

/** What is kept of an answer: all but what says how it was served. */
export type StoredResults = Omit<AdminExperimentResults, 'cached' | 'refreshLimited' | 'refreshFailed'>

/** Whether a refresh may go ahead: `taken` (it may, and is marked), `held` (one was made within a minute), or `unknown` (KV failed). */
export type RefreshTurn = 'taken' | 'held' | 'unknown'

const warn = (message: string, err: unknown) =>
  console.warn({ message, error: err instanceof Error ? err.message : String(err) })

/**
 * The results' cache in KV. Best effort both ways: a failed read is a miss and a failed write is
 * logged, so KV costs a call to RevenueCat at worst, never the answer.
 */
export class ResultsCache {
  constructor(private readonly kv: KVNamespace) {}

  /** The `ok` answer kept for [key] mapped to [variants] over the window. */
  async results(key: string, variants: string[], from: string, to: string): Promise<AdminExperimentResults | null> {
    const kept = await this.read(ResultsKey.results(key, await variantsTag(variants), from, to))
    return kept?.state === 'ok' ? kept : null
  }

  /** The failed read kept for the same, any state but `ok` and `not_connected`. */
  async failure(key: string, variants: string[], from: string, to: string): Promise<AdminExperimentResults | null> {
    const kept = await this.read(ResultsKey.failure(key, await variantsTag(variants), from, to))
    return kept === null || kept.state === 'ok' || kept.state === 'not_connected' ? null : kept
  }

  /**
   * Keeps [body] for [ttlSeconds]: an `ok` one as the answer, clearing any failure kept beside it; any
   * other under its own key, so it never overwrites the `ok` one.
   */
  async putResults(key: string, variants: string[], body: StoredResults, ttlSeconds: number): Promise<void> {
    const { from, to } = body.window
    const tag = await variantsTag(variants)
    const ok = body.state === 'ok'
    try {
      await this.kv.put(
        ok ? ResultsKey.results(key, tag, from, to) : ResultsKey.failure(key, tag, from, to),
        JSON.stringify(body),
        { expirationTtl: ttlSeconds },
      )
      if (ok) await this.kv.delete(ResultsKey.failure(key, tag, from, to))
    } catch (err) {
      warn('results cache write failed', err)
    }
  }

  private async read(name: string): Promise<AdminExperimentResults | null> {
    try {
      const raw = await this.kv.get(name, 'json')
      if (raw === null || typeof raw !== 'object') return null
      const parsed = AdminExperimentResults.safeParse({ ...raw, cached: true, refreshLimited: false })
      return parsed.success ? parsed.data : null
    } catch (err) {
      warn('results cache read failed', err)
      return null
    }
  }

  async options(chart: RcChart): Promise<RcSegmentOption[] | null> {
    try {
      const raw = await this.kv.get<unknown>(ResultsKey.options(chart), 'json')
      return Array.isArray(raw) ? (raw as RcSegmentOption[]) : null
    } catch (err) {
      warn('results options read failed', err)
      return null
    }
  }

  async putOptions(chart: RcChart, options: RcSegmentOption[]): Promise<void> {
    try {
      await this.kv.put(ResultsKey.options(chart), JSON.stringify(options), { expirationTtl: OptionsTtlSeconds })
    } catch (err) {
      warn('results options write failed', err)
    }
  }

  /**
   * Whether a refresh of [key] may go ahead now, marking it when it may, so a second within a minute
   * is `held`. A KV that fails is `unknown`, never `held`: nothing says a refresh was made. KV is not
   * atomic, so two at the same instant may both be `taken`: the limit is against a button pressed
   * again, not a flood, which the per-IP limit and RevenueCat's own 429 answer.
   */
  async takeRefresh(key: string): Promise<RefreshTurn> {
    try {
      if ((await this.kv.get(ResultsKey.refresh(key))) !== null) return 'held'
      await this.kv.put(ResultsKey.refresh(key), '1', { expirationTtl: RefreshTtlSeconds })
      return 'taken'
    } catch (err) {
      warn('results refresh mark failed', err)
      return 'unknown'
    }
  }
}

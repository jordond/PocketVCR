import { AdminExperimentResults, ResultsKvPrefix } from '@pocketvcr/shared'
import { sha256Hex } from '../../lib/hash'
import { logFailure } from '../../lib/log'
import type { RcChart, RcSegmentOption } from '../../lib/revenuecat-charts'

/**
 * Builds every key the results keep in KV `CONFIG`. All sit under `ResultsKvPrefix`, which differs
 * from the stored document's `remote_config`, so nothing that serves or lists the document can read
 * one (`experiment-results.cache.test.ts`).
 */
export const ResultsKey = {
  /**
   * Key for an answer for one experiment over one window, mapped to the arms tagged
   * `tag` (`variantsTag`). A publish that renames, adds or reorders an arm therefore
   * never gets the old mapping.
   */
  results: (key: string, tag: string, from: string, to: string) => `${ResultsKvPrefix}exp:${key}:${tag}:${from}:${to}`,
  /**
   * Key for the last failed read of the same. Kept apart so a failure never overwrites the
   * `ok` answer: the `fail:` segment differs from `exp:`, `options:` and `refresh:`,
   * whatever the experiment key.
   */
  failure: (key: string, tag: string, from: string, to: string) => `${ResultsKvPrefix}fail:${key}:${tag}:${from}:${to}`,
  /**
   * Key for the segments a chart offers, kept for a day.
   */
  options: (chart: RcChart) => `${ResultsKvPrefix}options:${chart}`,
  /**
   * Key a refresh sets for a minute. Another refresh of the same experiment waits it out.
   */
  refresh: (key: string) => `${ResultsKvPrefix}refresh:${key}`,
} as const

/**
 * Returns the first 12 hex digits of the SHA-256 of `variants` in order. Identifies the arms an
 * answer was mapped to.
 */
export const variantsTag = (variants: string[]): Promise<string> => sha256Hex(JSON.stringify(variants), 6)

const OptionsTtlSeconds = 86_400
/**
 * Time a refresh holds off the next one. KV's shortest expiry is a minute.
 */
const RefreshTtlSeconds = 60

/**
 * Stored part of an answer: everything except the fields that say how it was served.
 */
export type StoredResults = Omit<AdminExperimentResults, 'cached' | 'refreshLimited' | 'refreshFailed'>

/**
 * Whether a refresh may go ahead: `taken` (it may, and is marked), `held` (one was made within a
 * minute), or `unknown` (KV failed).
 */
type RefreshTurn = 'taken' | 'held' | 'unknown'

const warn = (message: string, err: unknown) => logFailure('warn', message, err)

/**
 * Caches the results in KV. Best effort both ways: a failed read is a miss and a failed write is
 * logged, so a KV failure costs a call to RevenueCat at worst, never the answer.
 */
export class ExperimentResultsCache {
  constructor(private readonly kv: KVNamespace) {}

  /**
   * Returns the `ok` answer kept for `key` mapped to `variants` over the window.
   */
  async results(key: string, variants: string[], from: string, to: string): Promise<AdminExperimentResults | null> {
    const kept = await this.read(ResultsKey.results(key, await variantsTag(variants), from, to))
    return kept?.state === 'ok' ? kept : null
  }

  /**
   * Returns the failed read kept for the same: any state but `ok` and `not_connected`.
   */
  async failure(key: string, variants: string[], from: string, to: string): Promise<AdminExperimentResults | null> {
    const kept = await this.read(ResultsKey.failure(key, await variantsTag(variants), from, to))
    return kept === null || kept.state === 'ok' || kept.state === 'not_connected' ? null : kept
  }

  /**
   * Keeps `body` for `ttlSeconds`. An `ok` body is kept as the answer and clears any failure kept
   * beside it. Any other body goes under its own key, so it never overwrites the `ok` one.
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
   * Decides whether a refresh of `key` may go ahead now, and marks it when it may, so a second one
   * within a minute is `held`. A failing KV gives `unknown`, never `held`, since nothing says a
   * refresh was made. KV is not atomic, so two refreshes at the same instant may both be `taken`.
   * The limit guards against a button pressed again, not a flood. The per-IP limit and RevenueCat's
   * own 429 handle a flood.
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

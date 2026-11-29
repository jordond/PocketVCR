// Stands in for `fetch`: answers RevenueCat's chart calls from the fixtures and records each one,
// so no test sends anything anywhere.
import { urlOf } from './outbound-guard'

export type Sent = { url: URL; authorization: string | null }

export type Answer = () => Response

/**
 * Builds a `fetch` that records each call and answers it with what `answerFor` returns for its URL
 * and its number (from 1). Throws on a call `answerFor` has no answer for.
 */
function recordingFetch(answerFor: (url: URL, call: number) => Answer | undefined) {
  const calls: Sent[] = []
  const fetchImpl = (async (input: RequestInfo | URL, init?: RequestInit) => {
    const url = urlOf(input)
    calls.push({ url, authorization: new Headers(init?.headers).get('authorization') })
    const answer = answerFor(url, calls.length)
    if (answer === undefined) throw new Error(`no answer stubbed for ${url.toString()}`)
    return answer()
  }) as typeof fetch
  return { fetchImpl, calls }
}

/**
 * Returns the chart a call to `url` names, `options` for a chart's options, or
 * undefined for any other URL.
 */
const routeOf = (url: URL): string | undefined => {
  const [, chart, options] = /\/charts\/([^/?]+)(\/options)?$/.exec(url.pathname) ?? []
  return options === undefined ? chart : 'options'
}

/**
 * Answers in turn, the last one again once they run out. A call with no answer throws.
 */
export const stubFetch = (...answers: Answer[]) =>
  recordingFetch((_, call) => answers[Math.min(call, answers.length) - 1])

/**
 * Answers by the chart a call names: `routes` maps `options` or a chart name to its answer.
 */
export const routeFetch = (routes: Record<string, Answer>) => recordingFetch((url) => routes[routeOf(url) ?? ''])

export const json =
  (body: unknown, status = 200, headers: Record<string, string> = {}): Answer =>
  () =>
    Response.json(body, { status, headers })

/**
 * Returns the chart a call asked for, or `options`, for asserting the order of calls.
 */
export const chartOf = ({ url }: Sent): string => routeOf(url) ?? url.pathname
